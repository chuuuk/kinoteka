package ua.kinoteka.app

import android.Manifest
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.MutableStateFlow
import ua.kinoteka.app.data.model.ThemeMode
import ua.kinoteka.app.ui.components.AnimatedSplashOverlay
import ua.kinoteka.app.ui.components.OtaUpdateDialog
import ua.kinoteka.app.ui.screens.AuthGateScreen
import ua.kinoteka.app.ui.screens.BulkImportScreen
import ua.kinoteka.app.ui.screens.EngineeringScreen
import ua.kinoteka.app.ui.screens.FilmDetailPagerScreen
import ua.kinoteka.app.ui.screens.GenreScreen
import ua.kinoteka.app.ui.screens.MainLibraryScreen
import ua.kinoteka.app.ui.screens.QuickSignInExportScreen
import ua.kinoteka.app.ui.screens.SettingsScreen
import ua.kinoteka.app.ui.screens.TmdbSearchScreen
import ua.kinoteka.app.ui.theme.KinotekaTheme
import ua.kinoteka.app.ui.viewmodel.MainViewModel
import ua.kinoteka.app.util.NotificationHelper
import java.net.URLDecoder
import java.net.URLEncoder

data class DeepLinkFilmTarget(
    val mediaType: String,
    val tmdbId: Int,
    val notificationId: String? = null,
    val token: Long = System.nanoTime()
)

private data class DetailOverlayEntry(
    val filmIds: List<String>,
    val initialIndex: Int,
    val fromPreview: Boolean,
    val scrollToThemedEpisodes: Boolean = false,
    val id: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_PREFILL_SEARCH_QUERY = "ua.kinoteka.app.EXTRA_PREFILL_SEARCH_QUERY"
    }

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory((application as KinotekaApp).repository)
    }

    private val pendingDeepLink = MutableStateFlow<DeepLinkFilmTarget?>(null)
    private val pendingPrefillSearch = MutableStateFlow<Pair<String, Long>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        // Keep OS splash briefly only while DataStore reads saved theme/palette (~10ms),
        // so frame 0 of Compose renders the exact user theme with zero color flash.
        splashScreen.setKeepOnScreenCondition { !viewModel.prefsLoaded.value }
        super.onCreate(savedInstanceState)

        val initialSystemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        applyEdgeToEdgeBars(isDark = initialSystemDark)
        handleIncomingIntent(intent)

        setContent {
            val prefs by viewModel.preferences.collectAsState()
            val deepLinkTarget by pendingDeepLink.collectAsState()
            val prefillSearch by pendingPrefillSearch.collectAsState()
            var showSplashOverlay by rememberSaveable { mutableStateOf(true) }

            val systemDark = isSystemInDarkTheme()
            val resolvedDark = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK, ThemeMode.AMOLED -> true
            }
            DisposableEffect(resolvedDark) {
                applyEdgeToEdgeBars(isDark = resolvedDark)
                onDispose {}
            }

            KinotekaTheme(
                themeMode = prefs.themeMode,
                colorPalette = prefs.colorPalette,
                customAccentColorArgb = prefs.customAccentColorArgb
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    KinotekaNavHost(
                        viewModel = viewModel,
                        pendingDeepLink = deepLinkTarget,
                        onConsumeDeepLink = { pendingDeepLink.value = null },
                        pendingPrefillSearch = prefillSearch,
                        onConsumePrefillSearch = { pendingPrefillSearch.value = null },
                        suppressDialogs = showSplashOverlay
                    )

                    if (showSplashOverlay) {
                        AnimatedSplashOverlay(
                            themeMode = prefs.themeMode,
                            colorPalette = prefs.colorPalette,
                            onFinished = { showSplashOverlay = false }
                        )
                    }
                }
            }
        }
    }

    private fun applyEdgeToEdgeBars(isDark: Boolean) {
        val barStyle = if (isDark) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        }
        enableEdgeToEdge(
            statusBarStyle = barStyle,
            navigationBarStyle = barStyle
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val prefillQuery = intent?.getStringExtra(EXTRA_PREFILL_SEARCH_QUERY)?.trim()
        if (!prefillQuery.isNullOrBlank()) {
            pendingPrefillSearch.value = prefillQuery to System.nanoTime()
            intent.removeExtra(EXTRA_PREFILL_SEARCH_QUERY)
        }
        parseDeepLinkIntent(intent)
    }

    private fun parseDeepLinkIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri: Uri = intent.data ?: return
        if (!uri.scheme.equals("kinoteka", ignoreCase = true)) return

        val host = uri.host?.lowercase()
        val mediaType = when (host) {
            "movie" -> "movie"
            "tv" -> "tv"
            else -> return
        }
        val tmdbId = uri.pathSegments.firstOrNull()?.toIntOrNull() ?: return
        val notifId = intent.getStringExtra(NotificationHelper.EXTRA_NOTIFICATION_ID)
        pendingDeepLink.value = DeepLinkFilmTarget(
            mediaType = mediaType,
            tmdbId = tmdbId,
            notificationId = notifId
        )
    }
}

private object Routes {
    const val MAIN = "main"
    const val DETAIL = "detail/{source}/{index}"
    const val GENRE = "genre/{name}"
    const val SEARCH = "search"
    const val BULK_IMPORT = "bulk_import"
    const val SETTINGS = "settings"
    const val ENGINEERING = "engineering"
    const val QUICK_SIGN_IN_EXPORT = "quick_signin_export?uid={uid}"

    fun detail(source: String, index: Int): String = "detail/$source/$index"
    fun genre(name: String): String = "genre/${URLEncoder.encode(name, "UTF-8")}"
    fun quickSignInExport(uid: String? = null): String =
        if (uid.isNullOrBlank()) "quick_signin_export"
        else "quick_signin_export?uid=${URLEncoder.encode(uid, "UTF-8")}"
}

@Composable
private fun KinotekaNavHost(
    viewModel: MainViewModel,
    pendingDeepLink: DeepLinkFilmTarget?,
    onConsumeDeepLink: () -> Unit,
    pendingPrefillSearch: Pair<String, Long>?,
    onConsumePrefillSearch: () -> Unit,
    suppressDialogs: Boolean = false
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val prefsLoaded by viewModel.prefsLoaded.collectAsState()
    val authState by viewModel.authState.collectAsState()
    val isOpeningExternal by viewModel.isOpeningExternalFilm.collectAsState()
    val otaState by viewModel.otaState.collectAsState()

    // Silent OTA check once per app launch against Firebase Hosting version.json
    LaunchedEffect(Unit) {
        viewModel.checkForOtaUpdateSilentlyOnce()
    }

    var activeDetailIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var notificationPermissionRequested by remember { mutableStateOf(false) }

    // Hoisted scroll states for MainLibraryScreen so List, Shelf/Grid, Discover & TabRow positions
    // survive detail screen open/close transitions and NavHost screen hops intact.
    val mainTabRowState = rememberLazyListState()
    val mainListStates = remember { mutableStateMapOf<String, LazyListState>() }
    val mainGridStates = remember { mutableStateMapOf<String, LazyGridState>() }
    val mainDiscoverListState = rememberLazyListState()

    // In-place overlay stack for FilmDetailPagerScreen opened from MainLibraryScreen so MainLibraryScreen
    // stays mounted in the composition tree (zero scroll reset on Back).
    var mainDetailOverlayStack by remember { mutableStateOf<List<DetailOverlayEntry>>(emptyList()) }
    var lastRenderedOverlayEntry by remember { mutableStateOf<DetailOverlayEntry?>(null) }
    mainDetailOverlayStack.lastOrNull()?.let { latest ->
        lastRenderedOverlayEntry = latest
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    // Clear stale overlays when user signs out
    LaunchedEffect(authState.isSignedIn) {
        if (!authState.isSignedIn) {
            mainDetailOverlayStack = emptyList()
            lastRenderedOverlayEntry = null
        } else if (!notificationPermissionRequested &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionRequested = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun openExternalFilmById(
        tmdbId: Int,
        mediaType: String,
        preselectedLists: List<String> = emptyList(),
        sourceTag: String = "external",
        openInMainOverlay: Boolean = false
    ) {
        viewModel.openExternalFilm(
            tmdbId = tmdbId,
            mediaType = mediaType,
            preselectedLists = preselectedLists,
            onReady = { filmId ->
                if (openInMainOverlay) {
                    mainDetailOverlayStack = mainDetailOverlayStack + DetailOverlayEntry(
                        filmIds = listOf(filmId),
                        initialIndex = 0,
                        fromPreview = false
                    )
                } else {
                    activeDetailIds = listOf(filmId)
                    navController.navigate(Routes.detail(sourceTag, 0))
                }
            },
            onError = { err ->
                Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Handle kinoteka://movie/{id} and kinoteka://tv/{id} deep links once user is signed in
    LaunchedEffect(pendingDeepLink, authState.isSignedIn) {
        val target = pendingDeepLink ?: return@LaunchedEffect
        if (!authState.isSignedIn) return@LaunchedEffect
        onConsumeDeepLink()
        if (!target.notificationId.isNullOrBlank()) {
            viewModel.markNotificationRead(target.notificationId)
        }
        openExternalFilmById(target.tmdbId, target.mediaType)
    }

    // Handle manual search handoff from ShareReceiverActivity («Знайти вручну»)
    LaunchedEffect(pendingPrefillSearch) {
        val (query, _) = pendingPrefillSearch ?: return@LaunchedEffect
        onConsumePrefillSearch()
        mainDetailOverlayStack = emptyList()
        navController.popBackStack(Routes.MAIN, inclusive = false)
        viewModel.updateSearchQuery(query)
    }

    val navEnterSpec = tween<androidx.compose.ui.unit.IntOffset>(260, easing = FastOutSlowInEasing)
    val navFadeInSpec = tween<Float>(240, easing = FastOutSlowInEasing)
    val navFadeOutSpec = tween<Float>(200, easing = FastOutSlowInEasing)

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        NavHost(
            navController = navController,
            startDestination = Routes.MAIN,
            enterTransition = {
                slideInHorizontally(initialOffsetX = { it / 4 }, animationSpec = navEnterSpec) +
                    fadeIn(animationSpec = navFadeInSpec)
            },
            exitTransition = {
                slideOutHorizontally(targetOffsetX = { -it / 10 }, animationSpec = navEnterSpec) +
                    fadeOut(animationSpec = navFadeOutSpec)
            },
            popEnterTransition = {
                slideInHorizontally(initialOffsetX = { -it / 10 }, animationSpec = navEnterSpec) +
                    fadeIn(animationSpec = navFadeInSpec)
            },
            popExitTransition = {
                slideOutHorizontally(targetOffsetX = { it / 4 }, animationSpec = navEnterSpec) +
                    fadeOut(animationSpec = navFadeOutSpec)
            }
        ) {
            composable(Routes.MAIN) {
                val mainUiMode = when {
                    !prefsLoaded || !authState.isInitialized -> 0 // Loading (behind splash)
                    !authState.isSignedIn -> 1 // Dedicated Auth Gate Screen
                    else -> 2 // Authenticated Main Library
                }
                AnimatedContent(
                    targetState = mainUiMode,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(260, easing = FastOutSlowInEasing)) togetherWith
                            fadeOut(animationSpec = tween(200, easing = FastOutSlowInEasing))
                    },
                    label = "authGateTransition",
                    modifier = Modifier.fillMaxSize()
                ) { mode ->
                    when (mode) {
                        0 -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background)
                            )
                        }

                        1 -> {
                            AuthGateScreen(
                                viewModel = viewModel,
                                onOpenSettings = {
                                    navController.navigate(Routes.SETTINGS)
                                }
                            )
                        }

                        else -> {
                            Box(modifier = Modifier.fillMaxSize()) {
                                MainLibraryScreen(
                                    viewModel = viewModel,
                                    tabRowState = mainTabRowState,
                                    listStates = mainListStates,
                                    gridStates = mainGridStates,
                                    discoverListState = mainDiscoverListState,
                                    isDetailOverlayOpen = mainDetailOverlayStack.isNotEmpty(),
                                    onOpenFilmDetail = { filmIds, index, fromPreview, scrollToThemed ->
                                        mainDetailOverlayStack = mainDetailOverlayStack + DetailOverlayEntry(
                                            filmIds = filmIds,
                                            initialIndex = index,
                                            fromPreview = fromPreview,
                                            scrollToThemedEpisodes = scrollToThemed
                                        )
                                    },
                                    onOpenNotificationFilm = { notif ->
                                        if (!notif.isRead) {
                                            viewModel.markNotificationRead(notif.id)
                                        }
                                        openExternalFilmById(
                                            tmdbId = notif.tmdbId,
                                            mediaType = notif.mediaType,
                                            openInMainOverlay = true
                                        )
                                    },
                                    onOpenGenre = { genre ->
                                        navController.navigate(Routes.genre(genre))
                                    },
                                    onOpenExternalFilm = { tmdbId, mediaType, preselectedLists ->
                                        openExternalFilmById(
                                            tmdbId = tmdbId,
                                            mediaType = mediaType,
                                            preselectedLists = preselectedLists,
                                            sourceTag = "search",
                                            openInMainOverlay = true
                                        )
                                    },
                                    onOpenSearchTmdb = {
                                        navController.navigate(Routes.SEARCH)
                                    },
                                    onOpenSettings = {
                                        navController.navigate(Routes.SETTINGS)
                                    }
                                )

                                // Keep MainLibraryScreen mounted underneath while FilmDetailPagerScreen is shown as an overlay
                                BackHandler(enabled = mainDetailOverlayStack.isNotEmpty()) {
                                    mainDetailOverlayStack = mainDetailOverlayStack.dropLast(1)
                                }

                                val activeOverlay = mainDetailOverlayStack.lastOrNull() ?: lastRenderedOverlayEntry
                                val fromPreviewAnim = activeOverlay?.fromPreview == true
                                AnimatedVisibility(
                                    visible = mainDetailOverlayStack.isNotEmpty() && activeOverlay != null,
                                    enter = if (fromPreviewAnim) {
                                        slideInVertically(
                                            initialOffsetY = { it / 5 },
                                            animationSpec = tween(260, easing = FastOutSlowInEasing)
                                        ) + fadeIn(tween(220, easing = FastOutSlowInEasing))
                                    } else {
                                        slideInHorizontally(initialOffsetX = { it / 4 }, animationSpec = navEnterSpec) +
                                            fadeIn(animationSpec = navFadeInSpec)
                                    },
                                    exit = if (fromPreviewAnim) {
                                        slideOutVertically(
                                            targetOffsetY = { it / 5 },
                                            animationSpec = tween(240, easing = FastOutSlowInEasing)
                                        ) + fadeOut(tween(190, easing = FastOutSlowInEasing))
                                    } else {
                                        slideOutHorizontally(targetOffsetX = { it / 4 }, animationSpec = navEnterSpec) +
                                            fadeOut(animationSpec = navFadeOutSpec)
                                    },
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    val entry = activeOverlay ?: return@AnimatedVisibility
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.background)
                                            .pointerInput(Unit) {}
                                    ) {
                                        key(entry.id) {
                                            FilmDetailPagerScreen(
                                                filmIdsSnapshot = entry.filmIds,
                                                initialIndex = entry.initialIndex,
                                                viewModel = viewModel,
                                                onBack = {
                                                    if (mainDetailOverlayStack.isNotEmpty()) {
                                                        mainDetailOverlayStack = mainDetailOverlayStack.dropLast(1)
                                                    }
                                                },
                                                onOpenGenre = { genre ->
                                                    navController.navigate(Routes.genre(genre))
                                                },
                                                onOpenOtherFilm = { tmdbId, mediaType ->
                                                    openExternalFilmById(
                                                        tmdbId = tmdbId,
                                                        mediaType = mediaType,
                                                        openInMainOverlay = true
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            composable(
                route = Routes.DETAIL,
                arguments = listOf(
                    navArgument("source") { type = NavType.StringType },
                    navArgument("index") { type = NavType.IntType }
                ),
                enterTransition = {
                    val src = targetState.arguments?.getString("source")
                    if (src == "preview") {
                        slideInVertically(
                            initialOffsetY = { it / 5 },
                            animationSpec = tween(260, easing = FastOutSlowInEasing)
                        ) + fadeIn(tween(220, easing = FastOutSlowInEasing))
                    } else {
                        slideInHorizontally(initialOffsetX = { it / 4 }, animationSpec = navEnterSpec) +
                            fadeIn(animationSpec = navFadeInSpec)
                    }
                },
                exitTransition = {
                    slideOutHorizontally(targetOffsetX = { -it / 10 }, animationSpec = navEnterSpec) +
                        fadeOut(animationSpec = navFadeOutSpec)
                },
                popEnterTransition = {
                    slideInHorizontally(initialOffsetX = { -it / 10 }, animationSpec = navEnterSpec) +
                        fadeIn(animationSpec = navFadeInSpec)
                },
                popExitTransition = {
                    val src = initialState.arguments?.getString("source")
                    if (src == "preview") {
                        slideOutVertically(
                            targetOffsetY = { it / 5 },
                            animationSpec = tween(240, easing = FastOutSlowInEasing)
                        ) + fadeOut(tween(190, easing = FastOutSlowInEasing))
                    } else {
                        slideOutHorizontally(targetOffsetX = { it / 4 }, animationSpec = navEnterSpec) +
                            fadeOut(animationSpec = navFadeOutSpec)
                    }
                }
            ) { entry ->
                val index = entry.arguments?.getInt("index") ?: 0
                FilmDetailPagerScreen(
                    filmIdsSnapshot = activeDetailIds,
                    initialIndex = index,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenGenre = { genre ->
                        navController.navigate(Routes.genre(genre))
                    },
                    onOpenOtherFilm = { tmdbId, mediaType ->
                        openExternalFilmById(tmdbId = tmdbId, mediaType = mediaType)
                    }
                )
            }

            composable(
                route = Routes.GENRE,
                arguments = listOf(
                    navArgument("name") { type = NavType.StringType }
                )
            ) { entry ->
                val rawName = entry.arguments?.getString("name").orEmpty()
                val genreName = runCatching { URLDecoder.decode(rawName, "UTF-8") }.getOrDefault(rawName)
                GenreScreen(
                    genreName = genreName,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenGenre = { nextGenre ->
                        navController.navigate(Routes.genre(nextGenre))
                    },
                    onOpenFilmDetail = { index, fromPreview ->
                        activeDetailIds = viewModel.filmsForGenre(genreName).map { it.id }
                        val source = if (fromPreview) "preview" else "genre"
                        navController.navigate(Routes.detail(source, index))
                    }
                )
            }

            composable(Routes.SEARCH) {
                TmdbSearchScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenFilmPreview = { tmdbId, mediaType, preselectedLists ->
                        openExternalFilmById(
                            tmdbId = tmdbId,
                            mediaType = mediaType,
                            preselectedLists = preselectedLists,
                            sourceTag = "search"
                        )
                    }
                )
            }

            composable(Routes.BULK_IMPORT) {
                BulkImportScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.SETTINGS) {
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenBulkImport = { navController.navigate(Routes.BULK_IMPORT) },
                    onOpenEngineering = { navController.navigate(Routes.ENGINEERING) },
                    onOpenQuickSignInExport = { preselectedUid ->
                        navController.navigate(Routes.quickSignInExport(preselectedUid))
                    }
                )
            }

            composable(
                route = Routes.QUICK_SIGN_IN_EXPORT,
                arguments = listOf(
                    navArgument("uid") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                val rawUid = entry.arguments?.getString("uid")
                val decodedUid = rawUid?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
                QuickSignInExportScreen(
                    viewModel = viewModel,
                    preselectedUserUid = decodedUid,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.ENGINEERING) {
                val libraryFilms by viewModel.allFilms.collectAsState()
                val sharedSyncStats by viewModel.sharedSyncStats.collectAsState()
                val savedPrefs by viewModel.savedPreferences.collectAsState()
                val tasteDiagnostics by viewModel.tasteDiagnostics.collectAsState()
                val connectedAiProviders = remember(savedPrefs) {
                    savedPrefs.aiRoutingConfig.connectedProvidersForTesting(
                        defaultGeminiKey = savedPrefs.geminiApiKeyOverride.ifBlank { BuildConfig.DEFAULT_GEMINI_API_KEY }
                    )
                }
                EngineeringScreen(
                    libraryFilms = libraryFilms,
                    sharedSyncStats = sharedSyncStats,
                    connectedAiProviders = connectedAiProviders,
                    tasteDiagnostics = tasteDiagnostics,
                    onBack = { navController.popBackStack() },
                    onTestAiProvider = { settings -> viewModel.testAiProvider(settings) },
                    onSearchStreaming = { titleUk, originalTitle, year ->
                        viewModel.searchStreamingLinks(titleUk, originalTitle, year)
                    },
                    onForceSyncSharedLists = { viewModel.forceSyncSharedLists() }
                )
            }
        }

        if (isOpeningExternal) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
    }

    if (!suppressDialogs && otaState.availableRelease != null) {
        OtaUpdateDialog(
            state = otaState,
            onDismiss = { viewModel.dismissOtaDialog() },
            onStartUpdate = { viewModel.downloadAndInstallOtaUpdate(context) }
        )
    }
}
