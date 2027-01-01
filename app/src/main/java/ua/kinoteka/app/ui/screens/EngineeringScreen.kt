package ua.kinoteka.app.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ua.kinoteka.app.BuildConfig
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.AiProviderSettings
import ua.kinoteka.app.data.model.AiProviderType
import ua.kinoteka.app.data.model.TasteDiagnosticsSnapshot
import ua.kinoteka.app.data.remote.SharedSyncStats
import ua.kinoteka.app.data.remote.StreamingSearchResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import ua.kinoteka.app.ui.components.KinotekaSnackbarHost
import ua.kinoteka.app.ui.util.rememberImeDismissal
import ua.kinoteka.app.util.AppLogger
import ua.kinoteka.app.util.LogLevel
import ua.kinoteka.app.util.NotificationHelper
import ua.kinoteka.app.util.TestNotificationType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EngineeringScreen(
    libraryFilms: List<FilmEntity> = emptyList(),
    sharedSyncStats: SharedSyncStats = SharedSyncStats(),
    connectedAiProviders: List<AiProviderSettings> = emptyList(),
    tasteDiagnostics: TasteDiagnosticsSnapshot = TasteDiagnosticsSnapshot(),
    onBack: () -> Unit,
    onTestAiProvider: suspend (AiProviderSettings) -> Result<String>,
    onSearchStreaming: suspend (titleUk: String, originalTitle: String?, year: Int?) -> List<StreamingSearchResult>,
    onForceSyncSharedLists: suspend () -> Result<String> = { Result.success("") }
) {
    val logs by AppLogger.logs.collectAsState()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val dismissIme = rememberImeDismissal()
    val onBackWrapped: () -> Unit = {
        dismissIme.dismiss()
        onBack()
    }

    val engineeringScrollState = rememberScrollState()
    val isEngineeringScrolled by remember {
        derivedStateOf { engineeringScrollState.value > 15 }
    }
    val engineeringHeaderAlpha by animateFloatAsState(
        targetValue = if (isEngineeringScrolled) 1f else 0f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "engineeringHeaderAlpha"
    )
    val engineeringHeaderColor = lerp(
        MaterialTheme.colorScheme.surfaceContainer,
        MaterialTheme.colorScheme.primary,
        0.04f
    )
    val animatedTopBarBg = engineeringHeaderColor.copy(alpha = engineeringHeaderAlpha)

    // All spoilers collapsed by default
    var changelogExpanded by remember { mutableStateOf(false) }
    var diagnosticsExpanded by remember { mutableStateOf(false) }
    var logsExpanded by remember { mutableStateOf(false) }
    var showTasteLogDialog by remember { mutableStateOf(false) }

    val likedFilms = remember(libraryFilms) { libraryFilms.filter { it.isWatched && it.tasteRating == 1 } }
    val dislikedFilms = remember(libraryFilms) { libraryFilms.filter { it.isWatched && it.tasteRating == -1 } }
    val neutralFilms = remember(libraryFilms) { libraryFilms.filter { it.isWatched && it.tasteRating == 0 } }
    val watchedUnratedFilms = remember(libraryFilms) { libraryFilms.filter { it.isWatched && it.tasteRating == null } }
    val favoriteFilms = remember(libraryFilms) { libraryFilms.filter { it.isFavorite } }
    val positiveSignalFilms = remember(libraryFilms) { libraryFilms.filter { (it.isWatched && it.tasteRating == 1) || it.isFavorite } }

    val dateFormat = remember { SimpleDateFormat("HH:mm:ss dd.MM.yyyy", Locale.US) }
    val fullTasteLogText = remember(libraryFilms, tasteDiagnostics) {
        buildString {
            appendLine("=== ДІАГНОСТИКА СМАКІВ ТА РЕКОМЕНДАЦІЙ ===")
            appendLine("[Підсумок сигналів]")
            appendLine("• Подобається (👍🏻): ${likedFilms.size}")
            appendLine("• Не сподобалось (👎🏻): ${dislikedFilms.size}")
            appendLine("• Під настрій (😐): ${neutralFilms.size}")
            appendLine("• Переглянуто без оцінки: ${watchedUnratedFilms.size}")
            appendLine("• Бажане (🔥): ${favoriteFilms.size}")
            appendLine()
            appendLine("[Позитивні сигнали (👍🏻 / 🔥)]")
            if (positiveSignalFilms.isEmpty()) {
                appendLine("(немає)")
            } else {
                positiveSignalFilms.forEach { f ->
                    val tag = if (f.tasteRating == 1 && f.isFavorite) "👍🏻 + 🔥" else if (f.tasteRating == 1) "👍🏻" else "🔥"
                    appendLine("• ${f.titleUk} (${f.year ?: "—"}) [$tag]")
                }
            }
            appendLine()
            appendLine("[Негативні обмеження (👎🏻)]")
            if (dislikedFilms.isEmpty()) {
                appendLine("(немає)")
            } else {
                dislikedFilms.forEach { f ->
                    appendLine("• ${f.titleUk} (${f.year ?: "—"}) [👎🏻]")
                }
            }
            appendLine()
            appendLine("[Останній Gemini контекст / промпт рекомендацій]")
            if (tasteDiagnostics.lastRecommendationPrompt != null) {
                val ts = tasteDiagnostics.lastRecommendationTimestamp?.let { dateFormat.format(Date(it)) } ?: ""
                appendLine("Час: $ts")
                appendLine(tasteDiagnostics.lastRecommendationPrompt)
            } else {
                appendLine("(ще не запускалося)")
            }
            appendLine()
            appendLine("[Останній вердикт «Чи підійде мені?»]")
            if (tasteDiagnostics.lastTasteVerdictText != null) {
                val ts = tasteDiagnostics.lastTasteVerdictTimestamp?.let { dateFormat.format(Date(it)) } ?: ""
                appendLine("Час: $ts")
                appendLine(tasteDiagnostics.lastTasteVerdictText)
            } else {
                appendLine("(ще не запускалося)")
            }
        }
    }

    // Dynamic per-provider AI test states
    val testingProviders = remember { mutableStateMapOf<AiProviderType, Boolean>() }
    val providerTestStatuses = remember { mutableStateMapOf<AiProviderType, Pair<Boolean, String>>() }

    // Shared lists force-sync diagnostic state
    var isSyncingSharedLists by remember { mutableStateOf(false) }

    // Streaming search diagnostics state
    var testTitleUk by remember { mutableStateOf("Дюна") }
    var testOriginalTitle by remember { mutableStateOf("Dune") }
    var testYear by remember { mutableStateOf("2021") }
    var isSearchingStreaming by remember { mutableStateOf(false) }
    var streamingResults by remember { mutableStateOf<List<StreamingSearchResult>>(emptyList()) }

    // Multi-type test notifications generator state
    var showTestNotificationsDialog by remember { mutableStateOf(false) }
    var isSendingAllNotifications by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showTestNotificationsDialog = true
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Дозвіл на сповіщення не надано — увімкніть його в налаштуваннях Android")
            }
        }
    }

    fun pickSampleFilmFor(index: Int): FilmEntity? {
        if (libraryFilms.isEmpty()) return null
        return libraryFilms[index % libraryFilms.size]
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { KinotekaSnackbarHost(snackbarHostState) },
        topBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = animatedTopBarBg,
                shadowElevation = 0.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TopAppBar(
                        title = {
                            Text(
                                text = "Інженерне меню",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = onBackWrapped) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Назад"
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            scrolledContainerColor = Color.Transparent
                        )
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f * engineeringHeaderAlpha),
                        thickness = 1.dp
                    )
                }
            }
        }
    ) { innerPadding ->
        val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = innerPadding.calculateTopPadding(),
                    start = innerPadding.calculateStartPadding(LocalLayoutDirection.current),
                    end = innerPadding.calculateEndPadding(LocalLayoutDirection.current)
                ),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .verticalScroll(engineeringScrollState)
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 84.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Версія та історія змін
            EngineeringAccordionCard(
                title = "Версія та історія змін",
                expanded = changelogExpanded,
                onToggle = { changelogExpanded = !changelogExpanded }
            ) {
                Text(
                    text = "Поточна версія: v${BuildConfig.APP_VERSION_NAME}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "v1.5.9\n" +
                        "• Спільна бібліотека без дублікатів у модалці «Додати в Кінотеку»: повторне використання канонічного ID, бейдж «Спільне», прибрано «Додати до себе» на картках, підсвітка наявних списків основним акцентом теми (окремо від вибраного) та блокування лише для точного збігу цільової вкладки.\n" +
                        "• Згорнутий блок «Про фільм / серіал / аніме / мультфільм / мультсеріал» із перемикачем у «Функції карток» (увімкнено за замовчуванням) та сортуванням у «Порядок блоків» (↑ / ↓), лінивим завантаженням TMDB (`append_to_response`), TTL-кешуванням, backoff для 429, українською локалізацією вікових рейтингів (US → 0+/6+/12+/13+/16+/18+) та нагород OMDb.\n" +
                        "• Оновлений лист фільмографії / платформи / студії (`TitleBrowseBottomSheet`): чисті відступи карток, прозорий низ під жестовою панеллю, липка шапка з розділювачем при скролі, статус бібліотеки/спільного та акцентна кнопка «+» у стилі пошуку.\n" +
                        "• Додано атрибуцію TMDB API та згадку JustWatch / OMDb у розділі «Опис застосунку».\n\n" +
                    "v1.5.8\n" +
                        "• Шаблон капсули оцінки у плашці перегляду з динамічним описом та відкатом рейтингу при натисканні «Скасувати».\n" +
                        "• Оновлені тексти сповіщень цифрового релізу («Серіал» / «Епізод» залежно від типу контенту та наявності сезону/серії).\n" +
                        "• Уніфікована термінологія підбірок («Підбірка», «Назва, вміст», «Редагувати наповнення», без елементів налаштування значків).\n" +
                        "• Перейменовано кнопки джерел на «Firebase проєкт» і «Повний конфіг» зі збереженням логіки обробки.\n" +
                        "• Виправлено обрізання тексту «Вибрано: N» у топбарі масового вибору за допомогою меню дій та зменшено верхній відступ футера в налаштуваннях.\n\n" +
                    "v1.5.7\n" +
                        "• Виправлення масового імпорту: каскад сезону 0, ізоляція `seriesKey`, очікування хмарних записів та очищення UTF-8 BOM у `KinotekaRepository.kt`.\n" +
                        "• Групування стеків серій у UI для спецвипусків сезону 0 та реакцій спільних списків.\n" +
                        "• Оновлений ШІ-промпт масового імпорту (дедуплікація за точним ключем, `season: 0`, британський «Офіс» 2001, порожній приклад `[]`) у `BulkImportScreen.kt` та `ShareReceiverActivity.kt`.\n\n" +
                    "v1.5.6\n" +
                        "• Фільтр «Мультсеріали» (MediaCategory.CARTOON_SERIES): чип типу контенту показується першим перед жанрами, дедублікація тегів та клікабельність чипів на картках, екрані деталей і в шорт-шиті.\n" +
                        "• Уніфікований VibeTagPill, гейтинг TV/аніме-серіалів (без TMDB для фільмів/мультфільмів) та регулярні сезони (1..N) окремо від спецвипусків.\n" +
                        "• Статус перегляду «Не переглянуто» / «Переглянуто» в акцентних кольорах теми; блок оцінки й «Ще раз?» показуються лише в «Переглянуто», а кольори блоку оцінки узгоджені з «Ще раз?».\n" +
                        "• Бейдж «Спільне / Спільний» у RoundedCornerShape(10.dp), уніфіковані теги й перемикачі сезонів у RoundedCornerShape(10.dp) із рамкою, єдина непрозора шапка з жирним заголовком на всіх екранах.\n" +
                        "• Акордеон і серії: компактна іконка ока для масової відмітки сезону, збереження активного сезону, фіксація кнопок «око» і «+» у верхньому рядку, плавне розкриття опису, біжучий рядок із паузою для довгих назв і святкова мітка лише за збігом.\n" +
                        "• Блок «Святкові й тематичні» з лічильником переглянутих під активний фільтр (включно з короткометражними роликами).\n" +
                        "• Прозорий низ під жестовою навігацією без підкладки та системного скраму (Light/Dark/AMOLED і модальні шторки).\n" +
                        "• Дані та синхронізація: видалення зі спільного списку іншим учасником без відкату під час злиття та захист імені користувача у Firebase при перевстановленні.\n\n" +
                        "v1.5.5\n" +
                        "• Покращили UI: плавніша анімація оцінки та кнопки «Ще раз», компактніші теги й прозорий низ під жестами.\n\n" +
                        "v1.5.4\n" +
                        "• Система оцінки смаків (👍🏻 / 👎🏻) на картці фільму з інтеграцією в Room, Firestore та кеш «Чи підійде мені?».\n" +
                        "• Врахування позитивних, негативних і нейтральних сигналів у промптах Gemini для рекомендацій та оцінки смаку.\n" +
                        "• Картка «Лог рекомендацій і смаків» в Інженерному меню (лічильники 👍🏻 / 👎🏻 / переглянуто без оцінки / 🔥, модальний перегляд, копіювання логу в буфер обміну).\n\n" +
                        "v1.5.3\n" +
                        "• Виправлено повторне спрацювання сповіщень про релізи після очищення або видалення сповіщень (додано постійне збереження ключів доставлених релізів у DataStore).\n\n" +
                        "v1.5.2\n" +
                        "• Виправлено відображення шапки на головному екрані: відновлено постійний тонований фон і нижню межу без миготіння при скролі.\n\n" +
                        "v1.5.1\n" +
                        "• Плавна анімація розгортання та згортання панелі сповіщень (expandVertically + fadeIn / shrinkVertically + fadeOut) з обробкою дотиків без ривків.\n" +
                        "• Єдиний стиль верхньої панелі (TopAppBar) на екранах Налаштувань та Головної бібліотеки (відповідно до екрана деталей) із ніжним тонованим фоном та тонкою нижньою межею при скролі.\n\n" +
                        "v1.5.0\n" +
                        "• Єдиний розділ «Спеціальні епізоди» на базі TMDB (звичайні сезони + Сезон 0 із фільтром коротких роликів і групуванням за святами, без ШІ-скрапінгу).\n" +
                        "• Додавання спецвипусків напряму в користувацькі підбірки без потрапляння в основний список «Подивитись».\n" +
                        "• Плоский спойлер «Спеціальні епізоди» у стилі «Схожі» з плавними анімаціями перемикання категорій та горизонтальними кнопками дій праворуч.\n" +
                        "• Відображення `Сезон X • Серія Y` жирним шрифтом на картках у підбірках і на екрані деталей, автопереклад описів спецвипусків, виправлення виходу з екрана деталей при додаванні серій.\n\n" +
                        "v1.4.9.1\n" +
                        "• Синхронізація прав адміністратора: єдиним джерелом правди для `isAdmin` у клієнті стало значення `users/{uid}.isAdmin` у Firestore (усунено перезапис `isAdmin = false` під час синхронізації та вилучено перевірки за хардкоженим email/UID перед записом `app_config/shared_keys`).\n" +
                        "• Правила безпеки Firestore: оновлено `firestore.rules` — запис у `app_config/{docId}` вимагає `isAdmin == true`, заборонено створення профілів із вказаним `isAdmin` та зміну поля `isAdmin` користувачами при оновленні.\n" +
                        "• ШІ-резерв OpenRouter: замінено застарілу модель `meta/muse-ember-1.1:free` на `nvidia/nemotron-3.5-super-vl:free`.\n\n" +
                        "v1.4.9\n" +
                        "• Епізоди та серії: замінено компактний текст «S{s}E{e}» на виразні підписи «Сезон {s} • Серія {e}» на картках, спецвипусках та тематичних добірках із збереженням стабільних ключів та сортування.\n" +
                        "• Тема за замовчуванням: перше встановлення застосунку автоматично слідує системній світлій/темній та динамічній палітрі OS («Як у системи»).\n" +
                        "• Оптимізація скролу та плавності UI: стабілізація recomposition-ключів, derivedStateOf для порогів скролу, запобігання перезапуску basicMarquee під час скролу, кешування ImageRequest для постерів.\n\n" +
                        "v1.4.8\n" +
                        "• Плавна зміна верхньої панелі на екрані деталей: поруч зі стрілкою назад замість лічильника плавно з'являється назва фільму з повільним біжучим рядком (і повертається назад при скролі вгору).\n" +
                        "• «Тематичні та святкові серії»: лаконічний спойлер-акордеон у ThemedEpisodesAccordion.kt без стекового зміщення задніх карток для запобігання накладанню на «Схожі» (збережено стекове відображення для колекцій/списків у FranchiseStackComponents.kt) та додавання окремих серій у «Подивитись» чи власні колекції через AppSnackbar.\n" +
                        "• Збереження прав адміністратора (`isAdmin == true` у Firestore `users/{uid}`) під час синхронізації профілю, навіть коли `ADMIN_EMAIL` порожній.\n" +
                        "• Усунення помилкових блокувань `model_refusal:themed_episodes` у `PromptInjectionGuard.kt` за наявності валідного списку епізодів.\n" +
                        "• Оновлені правила безпеки Firestore (`firestore.rules`) на базі `users/{uid}.isAdmin == true`.\n" +
                        "• Режисери стрічок: додано збереження режисерів у бібліотеці та гнучкий пошук по режисерах із підтримкою двомовної транслітерації (кирилиця <-> латиниця, напр. «нолан», «спілберг», «тарантіно») та автоматичним пошуком через TMDB Person Credits (`search/person` -> `/person/{id}/combined_credits`), коли стрічки відсутні в локальній бібліотеці.\n" +
                        "• Спецвипуски та тематичні серії: оновлено відображення спецвипусків у списку бібліотеки та колекціях у формі красивих стекових карток Material 3 із бейджем «Спецвипуски · N», можливістю додавання окремих спецвипусків у «Подивитись» чи власні колекції з миттєвими сповіщеннями AppSnackbar.\n\n" +
                        "v1.4.6\n" +
                        "• Додано інтерактивний перегляд стрічки у шторці «Додати в Кінотеку» (Share Receiver): натискання на картку знайденого фільму (окремо від чекбокса вибору) відкриває чисте модальне вікно з постером, українською та оригінальною назвою, рейтингом IMDb, жанрами й повним описом (із лінивим довантаженням та кешуванням), чіпами вибору списку («Подивитись», «Геловін», «Різдвяні / новорічні» тощо), кнопкою «+ Додати» та кнопкою «Закрити» для повернення до результатів пошуку.\n\n" +
                        "v1.4.5\n" +
                        "• Запуск CloudStream залишено виключно для спареного Android TV: прибрано запуск на тому самому пристрої, налаштування локального ADB та пов'язані діагностичні пункти; кнопка LiveTv у заголовку «Де подивитись» (ліворуч від оновлення, на телефонах і планшетах) показується лише коли підключено ТБ.\n" +
                        "• Додано копіювання української та оригінальної/англійської назви фільму довгим натисканням на екрані деталей із підтвердженням.\n" +
                        "• Додано спеціальний вайб-тег «Неочікуваний кінець» (генерується лише для стрічок зі справжнім несподіваним фіналом/твістом) та оновлено клікабельні вайб-теги: дотик відкриває шторку пошуку за тегом із миттєвим фільтром власної бібліотеки та кнопкою «Підібрати через ШІ» для пошуку нових стрічок.\n\n" +
                        "v1.4.0\n" +
                        "• Виправлено контрастність іконок та годинника системного рядка стану у світлій темі на всіх екранах, переходах і модальних шторках (включно з «Рекомендації»): додано динамічну синхронізацію isAppearanceLightStatusBars / isAppearanceLightNavigationBars для вікон активності та ModalBottomSheet.\n" +
                        "• Відновлено й покращено атмосферні вайб-теги на картках фільмів і серіалів: збалансовано генерацію 3–4 практичних тегів для всіх налаштованих ШІ-провайдерів із резервним перемиканням при порожній чи некоректній відповіді, неруйнівним злиттям Room/Firestore, відображенням у швидкому перегляді й на екрані деталей та ручною кнопкою «Підібрати вайб-теги» / оновлення.\n" +
                        "• Спрощено файл «Швидкого входу» під хмарну модель: стандартний експорт/імпорт акаунту містить виключно конфігурацію Firebase та Email/Пароль без ШІ-ключів (застарілі поля ключів у старих файлах ігноруються без перезапису app_config/shared_keys), а резервний експорт/імпорт ШІ-конфігу залишено тільки для адміністратора.\n" +
                        "• Кастомізація карток серіалів: додано перемикач «Тематичні серії серіалів» (вимкнено за замовчуванням) та налаштування порядку трьох акордеонів («Спеціальні епізоди», «Тематичні та святкові серії», «Схожі») кнопками ↑/↓ зі скиданням; новий блок «Тематичні та святкові серії» підбирає реальні серії зі звичайних сезонів за пресетами (Різдвяні / Новорічні, Геловінські, Інші святкові) або власною темою з відміткою перегляду оком, лічильником «X з Y» і синхронізацією у Firestore; оновлено метадані спецвипусків (S00E{N} · рік · тривалість та оригінальна назва).\n" +
                        "• Додано адаптивну підтримку планшетів і альбомної орієнтації (Compact / Medium / Expanded): багатоколонкова сітка бібліотеки на екранах від 600 dp, бокова навігація NavigationRail у широкому альбомному режимі, двоколонковий екран деталей (≥ 840 dp) та центрована максимальна ширина (720 dp) для Налаштувань, Інженерного меню, Експорту й Масового імпорту.\n\n" +
                        "v1.3.9\n" +
                        "• Уніфікована динамічна валідація ключів і моделей для всіх ШІ-провайдерів: прибрано жорсткі клієнтські перевірки префіксів/довжини ключів (AIza, sk-, gsk_ тощо), порожнє поле ключа ніколи не показує помилку, перевіряється саме введений slug у «Основна модель» живим HTTP-запитом із точним статусом (200 із назвою моделі та мс, 429 квота, 401/403 ключ, 404 модель), а збереження в app_config/shared_keys відбувається лише після успішної перевірки або фактичної зміни конфігу.\n" +
                        "• Очищено OpenRouter slug: усунено дублювання суфікса :free:free, прибрано застарілу модель meta-llama/llama-3.3-70b-instruct:free (резерв — meta/muse-ember-1.1:free, основна — openrouter/free).\n" +
                        "• Провайдер-нейтральний інтерфейс користувача: прибрано згадки конкретних ШІ-провайдерів («Gemini») з усіх користувацьких заголовків, шторки «Рекомендації», індикаторів прогресу, підказок та діалогів зі збереженням точних provider/model у логах та Інженерному меню.\n" +
                        "• «Експорт файлу швидкого входу» перетворено на повноцінний повноекранний маршрут із верхньою панеллю «Назад», прокручуваним контентом і закріпленою нижньою панеллю дій із navigationBarsPadding() та imePadding() без обрізання кнопок.\n" +
                        "• В Інженерному меню статичний «Тест Gemini» замінено на динамічні кнопки тестування виключно підключених та активних ШІ-провайдерів із назвою моделі.\n" +
                        "• Стабільність Firebase, TMDB і фонових нагадувань: усі операції запису/синхронізації Firebase переведено на lifecycle-безпечний repoScope (без скасування «The coroutine scope left the composition»), оптимізовано /tv/{id}/season/0 (1 запит на відкриття серіалу, HTTP 404 логується як INFO замість ERROR) та дедупліковано планування нагадувань про релізи.\n\n" +
                        "v1.3.8\n" +
                        "• Оновлено картку «Спеціальні епізоди» для серіалів: прибрано технічний підпис «Сезон 0» на користь чистого формату «Спецвипуск #N • Рік • Тривалість» (та «Special #N • Year • Runtime» для EN), виправлено узагальнені назви («Серія 1», «Серія 4») через підстановку реальних назв епізодів із TMDB та додано пакетну ШІ-локалізацію й генерацію стислих описів (1–2 речення) за один запит на серіал при першому розгортанні з локальним і хмарним кешуванням (tv_specials_cache) та збереженням TMDB fallback.\n" +
                        "• Виправлено каскад і перевірку моделей OpenRouter: видалено застарілу модель google/gemini-2.0-flash-exp:free (що спричиняла HTTP 404), оновлено безкоштовну модель за замовчуванням на openrouter/free (резерв — meta-llama/llama-3.3-70b-instruct:free), а кнопка «Перевірити та зберегти» тепер тестує саме введену модель у полі «Основна модель».\n" +
                        "• Виправлено верстку діалогу «Експорт файлу швидкого входу»: основна кнопка дії («Експорт .json» / «Створити .json») гарантовано залишається в один рядок без перенесення тексту.\n\n" +
                        "v1.3.7\n" +
                        "• Легкий «Швидкий вхід» та централізована синхронізація: кнопку перейменовано на «Обрати файл швидкого входу» (.json / .txt + поле вставки), а експортований .json містить лише Firebase + облікові дані без секретних API-ключів; акаунт адміністратора є єдиним джерелом правди для API/ШІ-конфігурації (захищено інтерфейсом та правилами firestore.rules).\n" +
                        "• Розширено «Адміністрування»: створення акаунтів Firebase Auth із паролем (через вторинний FirebaseApp без виходу адміністратора) поруч із попереднім додаванням, зміна Email/пароля та скидання пароля існуючих користувачів, видимість контактів, видалення користувача зі збереженням підпису «Додав:» у спільних списках та експорт персонального .json швидкого входу.\n" +
                        "• Реструктуризація Налаштувань: розділ «Джерела» (лише для адміністратора) присвячено виключно API, ШІ та зовнішнім сервісам; додано окремі спойлери «Функції карток» (Де подивитись, Відкрити на TV, Спеціальні епізоди, Схожі) і «Дані та бібліотека» (масовий імпорт, вкладки, бекапи, очищення); звичайні користувачі мають мінімальний профіль без технічних секцій.\n" +
                        "• Єдиний ШІ-шар із мультипровайдерною маршрутизацією (Gemini → Groq / OpenRouter / Mistral / OpenAI / Anthropic / Власний OpenAI-сумісний із Base URL), JSON імпортом/експортом, AES-256-GCM шифруванням ключів у Android Keystore, валідацією без перезапису валідних ключів, автоматичним тестом при підключенні (зелена галочка або локалізована причина помилки 401/403, 400/404, 429, 502/503, таймаут, мережа), short-circuit при помилці ключа та логуванням реального тіла відповіді сервера.\n" +
                        "• Оновлено картки, фільтри та сповіщення: «Порядок перегляду» згорнуто за замовчуванням із лічильником («0 з 5»); додано спойлери «Спеціальні епізоди» (Сезон 0 для серіалів, групування Різдвяні / Геловін / Інші, відмітка перегляду оком) і «Схожі» (ліниве завантаження TMDB + ШІ «Чому схоже» з кешуванням і швидким «+»); мультиселект у фільтрах «Жанр» і «Рік» («Жанр • 2», «Рік • 3», скидання через «Усі»); горизонтальний свайп для закриття нижніх сповіщень/Snackbar.\n\n" +
                        "v1.3.6\n" +
                        "• Додано виділений екран авторизації (Auth Gate) для неавторизованого стану зі спрощеною верхньою панеллю (логотип «Кінотека» + кнопка налаштувань без порожніх вкладок і пошуку), центрованою карткою входу («Вхід у Кінотеку», статус проєкту Firebase, поля Email/Пароль, роздільник «або» та акцентна кнопка «Швидкий вхід») і плавним переходом у бібліотеку після входу.\n" +
                        "• Додано інтуїтивний діалог «Швидкий вхід» із головною акцентною кнопкою «Обрати файл (.json / .txt)» та компактним полем вставки ключа/конфігу: розумний парсер автоматично розпізнає повний пакет швидкого входу (Firebase + TMDB/OMDb/Gemini + Email/Пароль із миттєвим автовходом) або базовий конфіг Firebase (google-services.json / JSON без пароля — підключає проєкт, підставляє Email і пропонує ввести пароль).\n" +
                        "• Спрощено налаштування для звичайних користувачів: неавторизовані бачать лише локальні налаштування («Вигляд», «Про застосунок», скидання, OTA); звичайні користувачі отримують компактну картку «Акаунт» в 1 дотик із модальним вікном (Ім'я користувача + Зберегти + Вийти), а технічні секції Firebase, API-ключів та адміністрування приховано.\n" +
                        "• Об'єднано інструменти адміністратора в єдиний розділ «Адміністрування» («Користувачі та видимість» + «API-ключі та швидкий вхід») з експортом готового .json для поточного адмін-акаунту, існуючого користувача або нового користувача з автоматичним створенням облікового запису у Firebase Auth через тимчасовий вторинний FirebaseApp без виходу адміністратора.\n\n" +
                        "v1.3.5\n" +
                        "• Повна адаптація анімованого спліш-екрана під усі 9 режимів тем і палітр (Блакитна, Синя, Лавандова, Смарагдова, Бургунді, Темна #101318, AMOLED #000000, Як у системи та Власний колір): фон, двоколірний векторний градієнт «К», колір напису «Кінотека» та фінальний зум-перехід тепер динамічно беруться з активної MaterialTheme.colorScheme і кастомного генератора кольорів, а системні панелі (enableEdgeToEdge) узгоджуються з 0-го кадру без миготіння.\n" +
                        "• Усунено білу обводку на темному/AMOLED спліші та стрибок масштабу на старті: створено чистий векторний res/drawable/ic_splash_logo.xml (108×108 dp, безпечна зона 66×66 dp, прозорий фон, без растрової рамки), а емблема «К» в AnimatedSplashOverlay стартує з scale = 1.0f / alpha = 1.0f і чисто переходить у зум крізь ліву основу «К» із м'яким 220 мс кросфейдом акцентного кольору.\n\n" +
                        "v1.3.4\n" +
                        "• Додано фірмовий анімований спліш-екран на Jetpack Compose (~1,85 с) із безшовним переходом від системного Android 12+ splash (androidx.core.splashscreen, фон #F7F7F3 у світлій і #101318 у темній темі): поява емблеми «К», плавний виїзд «Кінотека» з-за правого краю логотипа (clipToBounds), коротка пауза, експоненційний зум у синій фірмовий фон (#1E6BE6) і м'яке розчинення з можливістю пропустити дотиком; Firebase і бібліотека ініціалізуються паралельно у фоні.\n" +
                        "• Оновлено анімації поповера «Сповіщення»: виправлено відсутню анімацію відкриття через MutableTransitionState у кореневому оверлеї без мерехтіння, додано прив'язку масштабування до дзвіночка (pivot 0.82, 0.0) із пружинним відкриттям (~240 мс) і м'яким закриттям (~170 мс), анімований контейнер/іконку дзвіночка (Outlined ↔ Rounded + bounce) та плавні переходи елементів списку (Modifier.animateItem()).\n\n" +
                        "v1.3.3\n" +
                        "• Виправлено миттєве вимикання перемикача «Автопошук у CloudStream» у Кінотека TV на Android 14: оновлено конфігурацію accessibility_service_config.xml та явне оголошення com.kinoteka.tv.CloudStreamAutoSearchService у маніфесті, захищено всі методи життєвого циклу (onCreate, onServiceConnected, onAccessibilityEvent, onInterrupt, onUnbind, onDestroy) блоками try/catch (Throwable) із логуванням у «Логи ТБ».\n" +
                        "• Виправлено самозбіги бейджа «Спільне»: з індексації крос-акаунтних бібліотек і спільних списків суворо виключено поточний акаунт (за UID, email та ім'ям користувача), прибрано визначення «Спільне» лише за полем addedBy, а в поповері відображаються виключно сторонні акаунти.\n" +
                        "• Додано автоматичне закриття поповера «Спільне» на екрані деталей при початку прокрутки або перемиканні сторінки пейджера, щоб картка не «зависала» поверх верхньої панелі.\n\n" +
                        "v1.3.2\n" +
                        "• Виправлено помилку ExoPlayer 3003 (ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED) у CloudStream: прибрано надсилання HTML-сторінок через ACTION_SEND, натомість Кінотека TV копіює назву в буфер, запускає CloudStream та передає запит у новий фоновий сервіс автоматичного пошуку.\n" +
                        "• Додано автоматичний пошук усередині CloudStream на Android TV (CloudStreamAutoSearchService : AccessibilityService): самостійно відкриває вкладку пошуку, вводить назву стрічки (ACTION_SET_TEXT / ACTION_PASTE), запускає пошук і записує кроки у «Логи ТБ»; додано кнопку «Автопошук у CloudStream» зі статусом (Увімкнено / Вимкнено) на екрані Кінотека TV.\n" +
                        "• Виправлено хибні збіги посилань у «Де подивитись» (на кшталт «Субстанція» → «Разом 2015»): запроваджено сувору перевірку назви (українська або оригінальна, схожість Левенштейна / перетин слів ≥ 0.75, виключення бічних віджетів) та перевірку року випуску (±1 рік) із чистим переходом на пошук сайту за відсутності точного збігу.\n\n" +
                        "v1.3.1\n" +
                        "• Виправлено пряме передавання посилань українських плагінів (UASerials, UAKino, Eneyida, Kinoukr) у CloudStream (com.lagradost.cloudstream3) на Android 14 (API 34): прибрано блокуючу попередню перевірку queryIntentActivities (яка відкидала динамічні .cs3 розширення з 0 збігів) і впроваджено каскад прямої доставки ACTION_VIEW → ACTION_SEND (text/plain) → резервний запуск CloudStream із копіюванням назви в буфер.\n" +
                        "• Оновлено <queries> у маніфесті Кінотека TV (com.lagradost.cloudstream3, ACTION_VIEW https, ACTION_SEND text/plain) та додано точне логування успішного методу доставки ([ACTION_VIEW], [ACTION_SEND] або [FALLBACK]) у віддалені логи ТБ.\n\n" +
                        "v1.3.0\n" +
                        "• Спрощено запуск на Android TV: прибрано окрему кнопку «Відкрити на TV» на картці деталей і в швидкому перегляді, відновлено чисту кнопку «Де подивитись?» на всю ширину. Запуск на TV тепер працює адресно по кожному джерелу (UASerials, Eneyida, UAKino, Kinoukr) прямо всередині шторки «Де подивитись» із індикацією надсилання, галочкою підтвердження та підказкою «Відправлено на TV: <провайдер>».\n" +
                        "• Оновлено Кінотека TV (v1.3.0): постійний фоновий TvListenerService (START_STICKY + BootReceiver) маршрутизує обране посилання (uakino.best, eneyida.tv, uaserials.my, kinoukr.tv) напряму в українські плагіни CloudStream (com.lagradost.cloudstream3) через ACTION_VIEW із перевіркою queryIntentActivities та резервним запуском CloudStream із копіюванням назви в буфер.\n" +
                        "• Додано віддалені діагностичні логи Android TV (TvRemoteLogger → Firestore tv_devices/{id}/logs/latest, буфер 40 подій: життєвий цикл сервісу, дозвіл поверх вікон, оптимізація батареї, провайдер/URL, кількість збігів CloudStream та помилки) і кнопку «Логи ТБ» поруч із «Відключити» у Налаштування → Джерела → Відкрити на TV із переглядом у реальному часі, оновленням, очищенням і копіюванням.\n\n" +
                        "v1.2.11\n" +
                        "• Додано крос-акаунтне визначення спільних фільмів (контролюється матрицею видимості користувачів від адміністратора): коли видимість увімкнена, Кінотека індексує бібліотеки видимих контактів (users/{otherUid}/films) за tmdbId, imdbId та originalTitle + рік і миттєво позначає збіги по всіх вкладках («Подивитись», «Переглянуті», пошук, добірки, жанри).\n" +
                        "• На картках головного списку для спільних фільмів відображається біла іконка групи в нижньому лівому кутку постера; у шторці швидкого перегляду — чіп «👥 Спільний» поруч із роком; на екрані деталей — чіп «👥 Спільне» поруч із тривалістю та інтерактивний поповер зі списком акаунтів, у яких є ця стрічка (кругла літера, статус «У списку» / «Переглянуто» · дата та ім'я користувача).\n" +
                        "• Оновлено firestore.rules для автентифікованого читання users/{userId}/films зі збереженням ізоляції запису.\n\n" +
                        "v1.2.10\n" +
                        "• Усунено зайвий вертикальний проміжок між українською та оригінальною назвою на екрані деталей, у шторці швидкого перегляду та на картках списку: обидві назви згруповано в єдину ліву колонку поруч із круглими кнопками дій (36 dp) зі щільними інтервалами 4–6 dp.\n" +
                        "• Додано плавний горизонтальний marquee-скрол (Modifier.basicMarquee()) для довгих однорядкових метаданих («★ IMDb · рік · країна»), оригінальних назв та однорядкових заголовків замість обрізання трикрапкою.\n" +
                        "• Уніфіковано визначення спільних стрічок (спільний список або сторонній автор у addedBy) для стабільного відображення чіпа «👥 Спільне» з поповером автора на деталях, «👥 Спільний» у швидкому перегляді, білої іконки на постері в списку та галочок (✓) на активних чіпах «Добірки».\n\n" +
                        "v1.2.9\n" +
                        "• Оновлено екран деталей фільму за референсним макетом: прибрано сердечко з верхньої панелі, повернуто круглу кнопку «Бажане» (вогник) праворуч від назви, розділено метадані на 2 акуратні рядки («★ IMDb · рік · країна» без висячої крапки та «тривалість» + інтерактивний чіп «👥 Спільне» зі спливаючою карткою автора й датою), а жанри й вертикальний стек пігулок ШІ вайб-тегів розташовано в правій колонці.\n" +
                        "• Оновлено шторку швидкого перегляду: бейдж «👥 Спільний» поруч із роком, вирівнювання назви по лівому краю та чіпи «Добірки» з галочкою для активних списків.\n" +
                        "• Виправлено вирівнювання й обрізання довгих назв у головному списку бібліотеки (прибрано marquee-стрибок, додано TextAlign.Start і 2 рядки з трикрапкою), додано іконку спільного списку в нижньому лівому кутку постера та оновлено круглі кнопки «Бажане» й статусу перегляду.\n\n" +
                        "v1.2.8\n" +
                        "• Відновлено правила доступу до shared_lists у firestore.rules (виправлено PERMISSION_DENIED) та додано помітний бейдж «Спільне» (Icons.Rounded.Group) у шапці спільної вкладки, на картці фільму (у заголовку й біля «Додав: ...») і в швидкому перегляді, а також попередження перед видаленням зі спільного списку.\n" +
                        "• Покращено верстку детальної картки фільму: метадані праворуч від постера розділено на 2 акуратні однорядкові лінії («★ IMDb · рік» і «країна · тривалість») без висячих крапок, ШІ вайб-теги винесено у компактну горизонтальну стрічку на всю ширину під постером, а у верхній панелі навпроти лічильника відновлено окрему кнопку «Бажане» в 1 дотик.\n" +
                        "• Перенесено слухач команд Android TV у постійний фоновий ForegroundService (TvListenerService, START_STICKY) із автозапуском після перезавантаження ТВ (BootReceiver) та кнопкою «Вимкнути оптимізацію батареї» в Кінотека TV.\n" +
                        "• Додано автоматичний пошук прямого посилання плагіна перед відправкою на TV («Пошук посилання...»): кнопка «Відкрити на TV» сама знаходить і кешує пряме посилання та відкриває сторінку фільму безпосередньо в CloudStream (або копіює назву в буфер із підказкою, якщо прямого посилання немає).\n\n" +
                        "v1.2.7\n" +
                        "• Додано опційний Phone-to-TV CloudStream Bridge: новий легкий компаньйон-застосунок для Android TV (com.kinoteka.tv, kinoteka-tv-1.2.7.apk) зі сполученням за 4-значним кодом без входу в акаунт, перемикач «Відкрити на TV (CloudStream)» усередині спойлера «Джерела» під «Де подивитись», парну кнопку «Відкрити на TV» поруч із «Де подивитись?» на картках фільмів і кнопку надсилання на TV у шторці посилань.\n" +
                        "• Покращено розпізнавання й імпорт через «Поділитися»: каскадний багатомовний fallback-пошук IMDb (одночасний запит оригінальної й української назв із пріоритетом точного збігу originalTitle, альтернативна коротка назва altTitle від Gemini, зрізання префіксів на кшталт «The Killing of » та підзаголовків, зняття діакритиків), пряме розпізнавання посилань IMDb/TMDB і сторінок браузера (uakino.best тощо) + кнопка «Знайти вручну» при 0 збігів із підстановкою назви в головний пошук.\n" +
                        "• Додано сувору нормалізацію українських/латинських назв (TitleLocalizationHelper): автоматична фільтрація ієрогліфів/іноземних писемностей та суто російських літер (ы, э, ъ, ё) у пошуку, колекціях, деталях та імпорті з підстановкою en-US і пакетним кешованим перекладом на природну українську через gemini-3.5-flash-lite.\n\n" +
                        "v1.2.6\n" +
                        "• Виправлено скидання позиції прокрутки при поверненні з детальної картки фільму: головна бібліотека залишається в дереві композиції під оверлеєм FilmDetailPagerScreen, а стани скролу («Список», «Полиця», Discover та вкладки) збережено вище рівня переходу.\n" +
                        "• Виправлено стрибок списку в самий низ при зміні сортування (наприклад, IMDb ↓ ↔ IMDb ↑) або фільтрів: зміна критеріїв сортування й фільтрації тепер чисто повертає вигляд на початок (індекс 0).\n" +
                        "• Додано багаторівневий захист від промпт-ін'єкцій у всіх ШІ-функціях: локальний pre-flight санітайзер PromptInjectionGuard (нормалізація невидимих символів, ліміти 400/4000 символів, українські й англійські евристики, логування [Security/WARN] без витрати токенів), XML-екранування й ізоляція даних у тегах <untrusted_input>/<external_metadata>, мінімізація контексту бібліотеки та сувора перевірка відповідей Gemini ({\"blocked\": true}).\n\n" +
                        "v1.2.5\n" +
                        "• Додано кнопку «✨ Чи підійде мені?» у шторці швидкого перегляду (між «Де подивитись» та «Видалити з бібліотеки», видима за 15+ переглянутих стрічок і наявності Gemini-ключа) зі спільним діалогом вердикту та кешуванням за ID фільму без зайвих токенів.\n" +
                        "• Виправлено навігацію жестом «Назад» під час пошуку: покрокове зняття фокусу -> очищення пошукового запиту й повернення на вкладку бібліотеки замість закриття застосунку після повернення з картки фільму.\n" +
                        "• Перероблено контекстне меню вкладок у 3 змістові групи: «ШІ» («Наповнити», «Автосортувати» для «Подивитись»), «Вкладка» (об'єднане «Налаштувати», «Зробити головною» / неактивна «Головна ✓», «Поділитися») та відокремлене червоне «Видалити вкладку»; на порожніх власних вкладках додано кнопку «✨ Наповнити».\n" +
                        "• Проведено повний аудит іконок усього застосунку: усі залишкові Outlined/Default-іконки переведено на єдиний м'який стиль Icons.Rounded.* та Icons.AutoMirrored.Rounded.*.\n\n" +
                        "v1.2.4\n" +
                        "• Оновлено основну модель Gemini на gemini-3.5-flash-lite з упорядкованим ланцюжком fallback: gemini-3.5-flash-lite → gemini-3.5-flash.\n" +
                        "• Додано автоматичний перехід на наступну модель у ланцюжку при HTTP 404 (застаріла/недоступна модель) на додачу до HTTP 429/503 і таймаутів, а також усунено дублювання тексту помилок у логах і діалогах.\n" +
                        "• Виправлено помилку HTTP 400 INVALID_ARGUMENT для gemini-3.5-flash-lite: прибрано несумісні поля thinkingConfig та responseSchema з generationConfig у всіх запитах Gemini та уніфіковано формат запитів.\n\n" +
                        "v1.2.3\n" +
                        "• Виправлено помилки Gemini API (HTTP 404) у всіх ШІ-функціях: повністю прибрано застарілу модель gemini-2.0-flash, встановлено gemini-3.5-flash-lite як основну з fallback на gemini-3.5-flash лише на тимчасові 429/503/таймаути зі збереженням первинних помилок запиту.\n" +
                        "• Перероблено кнопку оцінки смаку на детальній картці фільму: замість червоної «Не рекомендую» — нейтральна «✨ Чи підійде мені?» (відображається лише за 15+ переглянутих стрічок), а діалог показує чіткий вердикт («Рекомендую», «Під настрій» або «Не рекомендую») та 2–3 конкретні причини українською з кешуванням за ID фільму.\n\n" +
                        "v1.2.2\n" +
                        "• Кнопку Gemini ✨ перенесено всередину капсули пошуку (1 тап відкриває «Рекомендації Gemini», а під час введення плавно змінюється на «✕»); дії «✨ Наповнити» та «✨ Автосортувати» (лише нерозподілені стрічки з «Подивитись») доступні у контекстному меню вкладок із безпечними відступами ≥16 dp і плавною scale+fade анімацією.\n" +
                        "• Стабілізовано перетягування вкладок (блокування стрибків LazyRow, поріг перетину 55% ширини сусіда, плавне підняття) та додано автоматичне зняття фокусу з пошуку після жесту «Назад» і згортання застосунку.\n" +
                        "• Єдині рекомендації Gemini без помилки HTTP 429: прибрано перемикач режимів і Google Search grounding, переведено на gemini-3.5-flash-lite + fallback gemini-3.5-flash, а результати розділено на суцільні картки «У вашій бібліотеці» та легші пунктирні картки «З бази IMDb» із вогником і кнопкою «+».\n" +
                        "• Додано пошук за описом сюжету («✨ Знайти за сюжетом»), ШІ вайб-теги на картці фільму (кешуються в Room та Firestore), хронологічний блок «Порядок перегляду» для багаточастинних франшиз і кнопку «Не рекомендую» (доступна після 15+ переглянутих стрічок).\n" +
                        "• Покращено розпізнавання скриншотів через «Поділитися в Кінотеку»: строга JSON-схема Gemini, паралельний двомовний пошук IMDb (оригінальна + українська назва), фокус на головній назві без сторонніх приквелів і дружня картка помилки замість сирого JSON.\n\n" +
                        "v1.2.1\n" +
                        "• Додано ШІ-рекомендації Gemini у пласкому меню кнопки ✨ («Наповнити», «Автосортування», «Рекомендації»): шторка з динамічними контекстними чіпами (час доби, день тижня, сезон/свята, добірка з бібліотеки) та миттєвим перемішуванням без витрати токенів.\n" +
                        "• Два режими джерел рекомендацій: «Моя бібліотека» (швидкий компактний індекс без квот пошуку) та «Бібліотека + Інтернет» (із Google Search grounding для пошуку святкових/спеціальних серій шоу та нових стрічок із додаванням в 1 дотик через «+»).\n" +
                        "• Двомовний пошук (uk-UA + en-US) і пошук за оригінальними назвами, розумне вилучення року з запиту («it 1990», «воно 1990»), синхронізація активних фільтрів зі списком «Знайдено в IMDb», виправлений режим «Не в бібліотеці» та рейтинг IMDb на окремому рядку карток пошуку.\n\n" +
                        "v1.2.0\n" +
                        "• Симетрична сітка 3×3 у розділі «Вигляд» (Блакитна, Синя, Лавандова / Смарагдова, Бургунді, Темна / AMOLED, Як у системи, Власний колір), нова палітра «Смарагдова», двоколірне прев'ю Light | Dark для «Як у системи» та інтеграція «Власного кольору» в сітку.\n" +
                        "• Перероблено міжкористувацьку синхронізацію спільних вкладок: канонічний listId, збереження ownerEmail та sharedWithEmails/sharedWithUids, три таргетовані real-time слухачі Firestore, оновлення назви на місці без дублікатів, правила firestore.rules та діагностика «Примусово синхронізувати спільні списки» в Інженерному меню.\n" +
                        "• Пріоритетні сповіщення про релізи для «Бажане» (вогник) із бейджем у поповері «Сповіщення» та посерійні сповіщення для серіалів із потижневим виходом серій (без повторів через DataStore) + новий тестовий сценарій «Вихід нової серії (Бажане)».\n" +
                        "• Двомовний пошук (uk-UA + en-US) і пошук за оригінальними назвами з розумним розпізнаванням року в запиті (наприклад, «it 1990», «воно 1990»), синхронізацією активних фільтрів для «Знайдено в IMDb», виправленим режимом «Не в бібліотеці» (із текстом та без нього) і рейтингом IMDb на окремому рядку карток пошуку.\n" +
                        "• Тиха перевірка OTA-оновлень при запуску (1 раз за сесію з запам'ятовуванням «Пізніше»), cache-busting для version.json з резервним GitHub API chuuuk/kinoteka, явна помилка при ручній перевірці та логування URL і versionCode.\n" +
                        "• Уніфікований плаский Material 3 стиль для всіх вбудованих банерів/Snackbar та поповера «Сповіщення» + виправлено іконку на кнопці «Скинути налаштування».\n\n" +
                        "v1.1.9\n" +
                        "• Виправлено стрибок горизонтальної панелі вкладок на початок (індекс 0): відкриття меню вкладки, закриття діалогів, перейменування або налаштування спільного доступу більше не скидають позицію прокрутки.\n" +
                        "• Перероблено перейменування вкладок на атомарне оновлення на місці зі збереженням спільного доступу (isShared / sharedWithUids), позиції в tabOrder, статусу головної вкладки, усіх фільмів списку, оптимістичним блокуванням проти відкату Firestore та без миготіння помилки дубліката.\n" +
                        "• Усунуто тремтіння (коливання висоти) та перезапис стану у діалозі «Спільний доступ»: стан зчитується одноразово при відкритті, список користувачів має фіксовані межі висоти (LazyColumn 120–220 dp) без анімації зміни висоти, а кнопки «Скасувати» / «Зберегти» стабільно закріплені знизу.\n\n" +
                        "v1.1.8\n" +
                        "• Додано фільтр «Бажане» (вогник) у панелі «Сортування та фільтри» з підтримкою серій/колекцій (включає серію, якщо хоча б один фільм у ній позначений як бажаний), лічильником активних фільтрів на кнопці та скиданням через «Скинути».\n" +
                        "• Додано перемикач «Бажане» (вогник) під час додавання фільмів через Gemini/Share-шторку «Додати в Кінотеку», на картках пошуку IMDb та у спливаючому банері підтвердження «додано у Подивитись» (із продовженням таймера автозакриття).\n" +
                        "• Прибрано прямокутний фон/тінь за скругленими кутами поповера «Сповіщення».\n" +
                        "• На картках серій у режимі «Полиця» замість «Серія • роки» відображається рейтинг IMDb та рік першого фільму серії (⭐ рейтинг • рік) і усунено обрізання тексту знизу.\n\n" +
                        "v1.1.7\n" +
                        "• Додано кнопку «Бажане» (вогник) у єдиному пласкому Material 3 стилі на картках «Полиці», «Списку» (ліворуч від ока з плавним загасанням та періодичним прокручуванням довгих назв) та на екрані деталей фільму з миттєвою синхронізацією у Firebase.\n" +
                        "• Повернуто швидкий перегляд картки за довгим натисканням на фільм; режим масового виділення перенесено в пункт «Редагувати» меню вкладки з кнопкою «Перейменувати» прямо в активній панелі та пакетними діями (переглянуто / у список / видалити).\n" +
                        "• Усунуто блимання вкладок під час перемикання: стабілізовано підсвітку активної вкладки при програмному скролі HorizontalPager і прибрано зайве перезапускання прокрутки при зміні лічильників.\n" +
                        "• Додано центровані посилання автора (LinkedIn та GitHub із векторними логотипами) у розділі «Про застосунок».\n" +
                        "• Додано генератор тестових системних сповіщень («Тест сповіщень») в Інженерному меню для всіх 4 сценаріїв + пакетний запуск «Усі по черзі».\n\n" +
                        "v1.1.6\n" +
                        "• Виправлено конфлікт жестів вкладок: довгий тап по вкладці більше ніколи не вмикає режим групового вибору фільмів — він запускає перетягування вкладки або відкриває меню дій вкладки, а режим вибору фільмів активується виключно довгим тапом по картці фільму.\n" +
                        "• Повністю перероблено перетягування вкладок: блокування скролу LazyRow під час перетягування, плавне підняття вкладки (scale 1.04x, zIndex), точна компенсація зміщення при обміні місцями, плавний автоскрол біля лівого/правого краю (з урахуванням кнопок «+» та Gemini) і миттєве збереження порядку без відкату.\n" +
                        "• Оновлено OTA-перевірку на GitHub Releases API із семантичним порівнянням версій та коректним запитом дозволу встановлення пакетів (REQUEST_INSTALL_PACKAGES).\n\n" +
                        "v1.1.5\n" +
                        "• Розділ «Бібліотека та списки» у Налаштуваннях перейменовано на «Джерела» та додано перемикач «Кнопка «Де подивитись»» (вимкнений за замовчуванням).\n" +
                        "• Уніфіковано іконку дзвіночка в шапці (Icons.Rounded.Notifications) та колір усіх трьох верхніх іконок дій.\n" +
                        "• Повне керування всіма вкладками: перетягування й зміна порядку будь-яких вкладок (включно з 3 системними), вибір головної вкладки («Головна») при запуску та видалення будь-якої вкладки з попередженням для системних і вибором нової головної при видаленні поточної.\n" +
                        "• Єдине глобальне скидання налаштувань («Скинути налаштування» з підтвердженням) повертає тему, вигляд, перемикач «Де подивитись», порядок і головну вкладку, видалені системні вкладки та фільтри до стандартних зі збереженням бібліотеки й власних списків.\n" +
                        "• Додано режим виключення у випадаючих фільтрах («Жанр», «Країна», «Рік») із м'якою червоною підсвіткою, індикатором −N та автозгортанням панелі фільтрів під час прокрутки списку вниз.\n\n" +
                        "v1.1.4\n" +
                        "• Додано роль адміністратора (налаштовується через ADMIN_EMAIL) та панель «Керування користувачами» в Налаштуваннях: список усіх користувачів зі статусами «Активний» / «Очікує входу», попереднє додавання за email і персональна матриця видимості контактів (allowedContacts).\n" +
                        "• Автоматичне об'єднання попередньо доданого профілю (users/pending_*) та посилань у спільних списках при першому вході користувача.\n\n" +
                        "v1.1.3\n" +
                        "• Інженерне меню: об'єднано діагностику пошуку фільмів та тест Gemini у єдиний спойлер «Тестування та діагностика», усі спойлери згорнуті за замовчуванням.\n\n" +
                        "v1.1.2\n" +
                        "• Додано пошук українських онлайн-кінотеатрів («Де подивитись») на повній картці та у швидкому перегляді: паралельний пошук на UASerials, Eneyida, UAKino та Kinoukr із прямими посиланнями або коректним резервним переходом на пошук сайту.\n" +
                        "• Додано інструмент діагностики «Перевірка пошуку фільмів» в Інженерному меню з HTTP-статусом, затримкою в мс, бейджем прямого/резервного посилання та швидким відкриттям у браузері.\n" +
                        "• Додано вбудовані OTA-оновлення через Firebase Hosting: тиха перевірка при запуску, ручна кнопка «Перевірити оновлення» у Налаштуваннях, діалог із прогресом завантаження та запуском системного інсталятора.\n\n" +
                        "v1.1.1\n" +
                        "• Перетягування вкладок перенесено в режим «Редагувати»: у звичайному режимі довгий тап без конфліктів відкриває контекстне меню, а в режимі редагування власні й спільні вкладки отримують ручку перетягування та миттєво переміщуються горизонтально без повторного довгого тапу.\n" +
                        "• У режимі «Редагувати» вимкнено вкладені кліки всередині карток (жанри, око, довгий тап) — будь-який дотик по картці перемикає виділення.\n" +
                        "• Плавний зсув слота вибору (0→38 dp, tween 220 мс) без стрибків висоти карток, атомарне пакетне видалення/скасування (одна транзакція Room + один WriteBatch Firestore без мерехтіння лічильника), збереження позиції скролу та точна кількість видалених фільмів у нижньому банері.\n\n" +
                        "v1.1.0\n" +
                        "• Контекстне меню вкладок і режим групового видалення: довгий тап по будь-якій вкладці відкриває «Редагувати», плавно трансформує шапку в панель вибору («Вибрано: N», «Вибрати всі», анімована кнопка «Видалити»), додає кружечки вибору в «Списку» та на «Полиці» з банером «Скасувати».\n" +
                        "• Кнопка «Видалити з бібліотеки» у нижній частині шторки швидкого перегляду з плавним закриттям і банером «Скасувати».\n" +
                        "• Повноекранний переглядач постера (натискання на постер у повній картці та швидкому перегляді): завантаження original-якості без блимання, pinch-to-zoom 1x–4x, панорамування, подвійний тап 1x↔2.2x.\n" +
                        "• Закріплено системні вкладки («Подивитись», «Переглянуті», «Переглянути ще раз») на початку та виправлено синхронізацію перетягування власних/спільних вкладок із HorizontalPager і автоцентруванням.\n\n" +
                        "v1.0.9\n" +
                        "• Збереження та автоматичне відновлення нікнейму з Firestore (users/{uid}) при виході та повторному вході.\n" +
                        "• Окрема напівекранна шторка «Опис застосунку» за 3 натискання на «Кінотека» у футері Налаштувань; Інженерне меню містить лише технічні інструменти.\n" +
                        "• Нагадування про світовий та цифровий релізи (TMDB release_dates + фонова перевірка переносів раз на 2 дні), єдиний центр «Сповіщення» під дзвіночком із бейджами релізів і перемикач у Налаштуваннях.\n" +
                        "• Виправлено 1-кадрове мерехтіння активної вкладки під час свайпу HorizontalPager (прив'язка безпосередньо до pagerState.targetPage).\n" +
                        "• Кнопка ✨ Помічника Gemini поруч із «+» у вкладках (наповнення списку за запитом та автосортування по вкладках із підтвердженням) і перемикач видимості в Налаштуваннях -> API-ключі.\n\n" +
                        "v1.0.8\n" +
                        "• Фірмові світлі нижні банери дій замість темних Snackbar: для перегляду («Скасувати» / «Переглянути ще раз») та додавання з IMDb («Скасувати» / «У список» із відкриттям шторки списків).\n" +
                        "• Кнопки статусу перегляду орієнтовані на дію («Переглянутий» / «Подивитись») на повній картці та в короткому перегляді без обрізання тексту.\n" +
                        "• Перетягування вкладок у стилі Telegram (довгий тап + горизонтальне переміщення для всіх вкладок зі збереженням у Firebase; короткий довгий тап без перетягування відкриває меню списку).\n" +
                        "• Динамічні нікнейми за UID (addedByUid) та фонове пакетне оновлення підпису «Додав:» при зміні імені користувача.\n" +
                        "• Підказка «Де взяти ключ?» поруч із порожніми полями TMDB, OMDb та Gemini у Налаштуваннях із прямим переходом на сайт.\n" +
                        "• Виправлено: скидання активної вкладки після видалення, відображення списку користувачів у «Новий список», відступ клавіатури (imePadding) у «Списки та добірки», миттєве оновлення пошуку при додаванні й зміні вкладки, плавний стан «Не турбувати» та миттєве збереження власного акцентного кольору.\n\n" +
                        "v1.0.7\n" +
                        "• Виправлено вирівнювання поповера «Рекомендації» (прив'язка до правого краю під дзвіночком із прозорими відступами 16 dp без обрізання тіней і кутів).\n" +
                        "• Виправлено відкриття фільмів зі спільних списків у повній картці та пейджері (відображаються всі фільми списку з точним індексом).\n" +
                        "• Очищено шаблон «Поділитися» від посилання на веб-домен і прибрано зайвий intent-filter із маніфесту.\n\n" +
                        "v1.0.6\n" +
                        "• Стеки франшиз (колекції TMDB) у бібліотеці («Список» з розгортанням частин, «Полиця» з бейджем ×N і шторкою), у пошуку IMDb (/search/collection) та блок «Частини серії (переглянуто X з Y)» на повній картці.\n" +
                        "• Фільтр «Не в бібліотеці» (TMDB Discover) для пошуку нових фільмів і серіалів за фільтрами навіть без тексту в пошуку.\n" +
                        "• Оновлено поповер рекомендацій: акцентне серце ♥ із bounce-анімацією, плавне scaleIn/fadeIn відкриття, приховування клавіатури.\n" +
                        "• Клікабельні посилання https://kinoteka-5e471.web.app/movie/{id} (та /tv/{id}) у «Поділитися» + кнопка швидкого поширення у короткому перегляді.\n" +
                        "• Виправлено стан «Не турбувати» (час і «Тихі сповіщення» ховаються/вимикаються при вимкненому DND).\n" +
                        "• Легкий JSON-бекап («Експорт бекапу (.json)», «Відновити з бекапу») і тихий локальний автобекап із фоновим дозавантаженням метаданих.\n\n" +
                        "v1.0.5\n" +
                        "• Видалено кнопку FAB «+» та об'єднано пошук у бібліотеці й IMDb: результати IMDb (з бейджем «IMDb», пунктирною рамкою та кнопкою швидкого додавання «+») відображаються прямо під результатами бібліотеки.\n" +
                        "• Рядок пошуку та фільтрів плавно згортається при прокрутці вниз і повертається при прокрутці вгору чи зміні папки (вкладки папок завжди закріплені).\n" +
                        "• Оновлено меню сповіщень: довгий тап відкриває дії «Перейти», «Подякувати» (із зворотним push-сповіщенням відправнику та бейджем ✓) і «Видалити», додано кнопку «Очистити всі».\n" +
                        "• Плавна анімація розгортання списку користувачів у діалозі «Новий список».\n\n" +
                        "v1.0.4\n" +
                        "• Кнопка «Тест Gemini» у Інженерному меню оформлена в єдиному стилі карток-акордеонів і розміщена під «Логами».\n" +
                        "• У «Пошуку в IMDb» тепер можна натиснути на будь-яку картку результату, щоб відкрити повну сторінку фільму/серіалу з повним описом, рейтингом, трейлером та кнопкою «Додати в бібліотеку».\n\n" +
                        "v1.0.3\n" +
                        "• Основна модель Gemini: gemini-flash-lite-latest (без thinking-навантаження, найшвидше розпізнавання) з автоматичним fallback на gemini-3.8-flash (thinkingBudget: 0) при 404/429/503 або таймауті.\n" +
                        "• Детальне логування моделі, HTTP-коду, тривалості у мс і перших 200 символів відповіді та кнопка «Тест Gemini» у Інженерному меню.\n\n" +
                        "v1.0.2\n" +
                        "• Виправлено помилку «Не вдалося прочитати зображення» для тимчасових URI скриншотів (одноразове читання у ByteArray + запасні openAssetFileDescriptor та ImageDecoder для HEIF/10-bit).\n" +
                        "• Додано імпорт фільмів і серіалів через «Поділитися» текстом або посиланням (text/plain): зчитування метаданих URL (<title>, og:title, og:description), витяг усіх назв через Gemini та групове додавання чеклістом.\n\n" +
                        "v1.0.1\n" +
                        "• Виправлено 45-секундний таймаут Gemini: окремий OkHttpClient із HTTP/1.1, пріоритетним IPv4 DNS, таймаутами 15/30/20/45 с, декодуванням inSampleSize до ≤800px (JPEG 70%), автоповтором без thinkingConfig при HTTP 400 та детальними діагностичними логами.\n" +
                        "• Додано розділ «Сповіщення» в Налаштуваннях із розкладом «Не турбувати» (за замовчуванням 23:00–07:00), перемикачем «Тихі сповіщення» та 3 живими індикаторами системних дозволів.\n" +
                        "• Два канали сповіщень (зі звуком та тихий) і надійна фонова доставка кожні 5 хв через AlarmManager (setExactAndAllowWhileIdle + BOOT_COMPLETED) разом із WorkManager.\n\n" +
                        "v1.0.0\n" +
                        "• Плавна навігація свайпами між папками через HorizontalPager із двосторонньою синхронізацією вкладок, автопрокруткою верхньої панелі та збереженням окремої позиції скролу для кожної папки.\n" +
                        "• Узгоджені анімації переходів між усіма екранами (slide + fade 260 мс FastOutSlowInEasing).\n" +
                        "• Плавне переміщення карток у списку й на полиці (animateItem з spring-розміщенням), кросфейд перемикання вигляду, анімовані кольори вкладок/фільтрів/ока та тактильний масштаб натискання (0.96f).\n" +
                        "• Виправлено перехід зі Швидкого перегляду у Повну картку: плавне закриття ModalBottomSheet без накладання тексту й мерехтіння фону.\n\n" +
                        "v0.0.6\n" +
                        "• Сувора ізоляція даних по акаунтах: особисті фільми/списки у users/{uid}/films і users/{uid}/lists, спільні списки у shared_lists/{listId}, одноразова міграція legacy films_db та повне очищення кешу Room при виході.\n" +
                        "• Стабільна синхронізація каталогу користувачів (users) при запуску, вході та імпорті конфігу Firebase.\n" +
                        "• Нативні системні сповіщення Android про нові рекомендації (real-time + фонова перевірка WorkManager кожні 15 хв) із відкриттям картки фільму.\n" +
                        "• Кнопка «Очистити мою бібліотеку» у Налаштуваннях -> Акаунт із збереженням спільних списків.\n" +
                        "• Прискорене розпізнавання скриншотів Gemini: thinkingBudget=0, maxOutputTokens=150, JPEG 75% (≤1024px) та таймаут 45 с.\n\n" +
                        "v0.0.5\n" +
                        "• Видалено офлайн-режим: єдиний хмарний вхід із каталогом користувачів Firestore.\n" +
                        "• Сповіщення (дзвіночок у шапці), рекомендації між користувачами, deep links kinoteka:// та вибірковий спільний доступ до списків.\n" +
                        "• Інвертовано іконку ока (відкрите — не переглянуто, перекреслене — переглянуто).\n" +
                        "• Виправлено кліпінг ripple-ефекту, додано спливаючу бульбашку меню вкладок.\n" +
                        "• Живий попередній перегляд налаштувань (Зберегти / Скасувати), кнопка скидання та оновлений футер.\n" +
                        "• Прямий перехід у YouTube для трейлерів, оновлений пошук IMDb та Gemini endpoint gemini-flash-latest із заголовком X-goog-api-key.\n\n" +
                        "v0.0.4\n" +
                        "• Контрастна шапка з динамічним градієнтним логотипом «K», закріплена кнопка «+», спільні списки, візуальна сітка тем.\n\n" +
                        "v0.0.3\n" +
                        "• Свайп вгору у швидкому перегляді, плавний швидкий скрол, миттєва синхронізація, щільність списку.\n\n" +
                        "v0.0.2\n" +
                        "• Універсальний імпорт конфігу, автосинхронізація API-ключів, компактна картка, локалізація країн.\n\n" +
                        "v0.0.1\n" +
                        "• Перший реліз Кінотеки.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 2. Тестування та діагностика (collapsed by default: Перевірка пошуку фільмів + Тест Gemini)
            EngineeringAccordionCard(
                title = "Тестування та діагностика",
                expanded = diagnosticsExpanded,
                onToggle = { diagnosticsExpanded = !diagnosticsExpanded }
            ) {
                Text(
                    text = "Перевірка пошуку фільмів",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Тестує паралельний пошук на UASerials, Eneyida, UAKino та Kinoukr у реальному часі.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = testTitleUk,
                    onValueChange = { testTitleUk = it },
                    label = { Text("Українська назва") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = testOriginalTitle,
                        onValueChange = { testOriginalTitle = it },
                        label = { Text("Оригінальна назва") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1.6f)
                    )
                    OutlinedTextField(
                        value = testYear,
                        onValueChange = { input ->
                            testYear = input.filter { it.isDigit() }.take(4)
                        },
                        label = { Text("Рік") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(0.9f)
                    )
                }

                Button(
                    onClick = {
                        if (isSearchingStreaming) return@Button
                        val cleanTitle = testTitleUk.trim()
                        val cleanOrig = testOriginalTitle.trim().takeIf { it.isNotBlank() }
                        val parsedYear = testYear.trim().toIntOrNull()
                        if (cleanTitle.isBlank() && cleanOrig.isNullOrBlank()) {
                            scope.launch {
                                snackbarHostState.showSnackbar("Вкажіть назву фільму для перевірки")
                            }
                            return@Button
                        }
                        isSearchingStreaming = true
                        scope.launch {
                            streamingResults = onSearchStreaming(
                                cleanTitle.ifBlank { cleanOrig.orEmpty() },
                                cleanOrig,
                                parsedYear
                            )
                            isSearchingStreaming = false
                        }
                    },
                    enabled = !isSearchingStreaming,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isSearchingStreaming) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Перевірка...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.TravelExplore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Перевірити пошук")
                    }
                }

                if (streamingResults.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        streamingResults.forEach { item ->
                            val rowShape = RoundedCornerShape(12.dp)
                            Surface(
                                shape = rowShape,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (item.isDirectLink) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(rowShape)
                                    .clickable {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(item.url))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        runCatching { context.startActivity(intent) }
                                    }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${item.serviceName} • ${item.domain}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (item.isDirectLink) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHighest
                                            }
                                        ) {
                                            Text(
                                                text = if (item.isDirectLink) "Пряме посилання" else "Резервний пошук",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = if (item.isDirectLink) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = item.statusDetail,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = if (item.httpCode in 200..299 && item.isDirectLink) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = item.url,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                textDecoration = TextDecoration.Underline
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = "Відкрити у браузері",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                Text(
                    text = "Тест підключених ШІ-моделей",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Перевіряє підключення, HTTP-статус і затримку для кожного активного ШІ-провайдера.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (connectedAiProviders.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Немає підключених ШІ-провайдерів. Налаштуйте ключ і модель у Налаштування → Джерела.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                } else {
                    connectedAiProviders.forEach { providerSettings ->
                        val providerType = providerSettings.type
                        val isTesting = testingProviders[providerType] == true
                        val statusPair = providerTestStatuses[providerType]

                        OutlinedButton(
                            onClick = {
                                if (isTesting) return@OutlinedButton
                                testingProviders[providerType] = true
                                scope.launch {
                                    val res = onTestAiProvider(providerSettings)
                                    testingProviders[providerType] = false
                                    res.fold(
                                        onSuccess = { summary ->
                                            val msg = "${providerType.labelUk} OK: $summary"
                                            providerTestStatuses[providerType] = true to msg
                                            snackbarHostState.showSnackbar(msg)
                                        },
                                        onFailure = { err ->
                                            val msg = err.message ?: "Помилка тесту ${providerType.labelUk}"
                                            providerTestStatuses[providerType] = false to msg
                                            snackbarHostState.showSnackbar(msg)
                                        }
                                    )
                                }
                            },
                            enabled = !isTesting,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isTesting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Тестування ${providerType.labelUk}...",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Text(
                                        text = providerType.labelUk,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = providerSettings.effectiveModel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        statusPair?.let { (ok, statusText) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (ok) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (ok) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                    } else {
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    color = if (ok) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                Text(
                    text = "Тест сповіщень",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Надсилає реальні системні сповіщення Android для перевірки рекомендацій, подяк та релізів.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !NotificationHelper.hasNotificationPermission(context)
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else if (!NotificationHelper.areNotificationsEffectivelyEnabled(context)) {
                            scope.launch {
                                snackbarHostState.showSnackbar("Сповіщення вимкнено в системних налаштуваннях Android")
                            }
                            NotificationHelper.openNotificationSettings(context)
                        } else {
                            showTestNotificationsDialog = true
                        }
                    },
                    enabled = !isSendingAllNotifications,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isSendingAllNotifications) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Надсилання сповіщень...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Тест сповіщень",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                Text(
                    text = "Синхронізація спільних списків",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Вихідні спільні списки: ${sharedSyncStats.outgoingCount} • Вхідні від інших: ${sharedSyncStats.incomingCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = {
                        if (isSyncingSharedLists) return@OutlinedButton
                        isSyncingSharedLists = true
                        scope.launch {
                            val res = onForceSyncSharedLists()
                            isSyncingSharedLists = false
                            res.fold(
                                onSuccess = { summary ->
                                    snackbarHostState.showSnackbar(
                                        summary.ifBlank { "Спільні списки синхронізовано" }
                                    )
                                },
                                onFailure = { err ->
                                    snackbarHostState.showSnackbar(
                                        err.message ?: "Помилка синхронізації спільних списків"
                                    )
                                }
                            )
                        }
                    },
                    enabled = !isSyncingSharedLists,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isSyncingSharedLists) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Синхронізація...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Примусово синхронізувати спільні списки",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                Text(
                    text = "Лог рекомендацій і смаків",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Аналіз сигналів смакового профілю та останніх запитів рекомендацій у пам'яті:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("👍🏻 Подобається", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${likedFilms.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("👎🏻 Не сподо.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${dislikedFilms.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("👁️ Без оцінки", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${watchedUnratedFilms.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🔥 Бажане", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${favoriteFilms.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showTasteLogDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.TravelExplore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Показати лог")
                    }
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(fullTasteLogText))
                            scope.launch {
                                snackbarHostState.showSnackbar("Повний лог рекомендацій і смаків скопійовано")
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Копіювати")
                    }
                }
            }

            // 3. Логи (collapsed by default)
            EngineeringAccordionCard(
                title = "Логи (${logs.size})",
                expanded = logsExpanded,
                onToggle = { logsExpanded = !logsExpanded }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(AppLogger.formatForClipboard()))
                            scope.launch {
                                snackbarHostState.showSnackbar("Логи скопійовано в буфер обміну")
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Копіювати логи")
                    }
                    TextButton(onClick = { AppLogger.clear() }) {
                        Text("Очистити")
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 380.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    if (logs.isEmpty()) {
                        Text(
                            text = "Записів поки немає",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            logs.forEach { entry ->
                                val color = when (entry.level) {
                                    LogLevel.ERROR -> MaterialTheme.colorScheme.error
                                    LogLevel.WARN -> MaterialTheme.colorScheme.tertiary
                                    LogLevel.INFO -> MaterialTheme.colorScheme.onSurface
                                }
                                Text(
                                    text = "[${entry.timestamp}] [${entry.source.label}] ${entry.message}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    color = color
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showTestNotificationsDialog) {
        AlertDialog(
            onDismissRequest = { showTestNotificationsDialog = false },
            shape = RoundedCornerShape(18.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = {
                Text(
                    text = "Тест сповіщень",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Оберіть тип сповіщення для перевірки у шторці Android:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TestNotificationType.entries.forEachIndexed { idx, type ->
                        val itemShape = RoundedCornerShape(12.dp)
                        Surface(
                            shape = itemShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(itemShape)
                                .clickable {
                                    showTestNotificationsDialog = false
                                    val sent = NotificationHelper.sendTestNotification(
                                        context = context,
                                        type = type,
                                        sampleFilm = pickSampleFilmFor(idx)
                                    )
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (sent) "Надіслано: ${type.labelUk}"
                                            else "Не вдалося надіслати сповіщення"
                                        )
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = type.labelUk,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showTestNotificationsDialog = false
                        if (isSendingAllNotifications) return@Button
                        isSendingAllNotifications = true
                        scope.launch {
                            var sentCount = 0
                            TestNotificationType.entries.forEachIndexed { idx, type ->
                                if (NotificationHelper.sendTestNotification(
                                        context = context,
                                        type = type,
                                        sampleFilm = pickSampleFilmFor(idx)
                                    )
                                ) {
                                    sentCount++
                                }
                                if (idx < TestNotificationType.entries.lastIndex) {
                                    delay(700L)
                                }
                            }
                            isSendingAllNotifications = false
                            snackbarHostState.showSnackbar("Надіслано тестових сповіщень: $sentCount")
                        }
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Усі по черзі")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTestNotificationsDialog = false }) {
                    Text("Закрити")
                }
            }
        )
    }

    if (showTasteLogDialog) {
        AlertDialog(
            onDismissRequest = { showTasteLogDialog = false },
            title = { Text("Лог рекомендацій і смаків") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = fullTasteLogText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(fullTasteLogText))
                    scope.launch {
                        snackbarHostState.showSnackbar("Лог скопійовано в буфер обміну")
                    }
                }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Копіювати")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTasteLogDialog = false }) {
                    Text("Закрити")
                }
            }
        )
    }
}

@Composable
private fun EngineeringAccordionCard(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "engineeringChevron"
    )

    val cardShape = RoundedCornerShape(16.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(rotation)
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
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                    content()
                }
            }
        }
    }
}
