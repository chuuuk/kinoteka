# Кінотека — Release 1.5.7 Changelog

- **Модуль:** `:app` (модуль `:tv`, `keystore.properties`, `kinoteka-release.jks`, `versionName`/`versionCode` не змінювались)
- **Не змінювались untracked/unstaged артефакти:** `changes.diff`, `header-fix.patch`
- **Тести:** `:app:compileDebugKotlin :app:testDebugUnitTest --no-daemon` — `38` passed, `0` failed (exit code `0`)

## Основні зміни 1.5.7

### Strict Series → Season → Episode Architecture & Unified Stack Grouping
- Enforced strict relational model for TV and animated series (`Series → Season → Episode`) with canonical parent keys (`parentCanonicalKey`, `parentTmdbId`, `parentImdbId`) and series stack keys (`seriesStackKey`, `seriesStackId`) in `FilmEntity`.
- Added Room database migration 16 → 17 (`AppDatabase.kt`), adding columns `parentTmdbId`, `parentImdbId`, `parentCanonicalKey`, `episodeTitle`, `episodeAirYear`, `seriesStackKey`, `seriesStackId`.
- Updated Firestore serialization and deserialization in `FirebaseManager.kt` to persist and sync parent-episode relationships without data loss.
- Refined candidate selection and anti-adaptation scoring in `BulkImportResolver` and `BulkImportPlanner` to score by exact entity identity, reject/penalize foreign remakes and adaptations (e.g. Russian adaptations of *The Office* or *How I Met Your Mother*), and penalize low-vote clones, parodies, spin-offs, and specials.
- Implemented batched 2-phase import planning and parent resolution caching in memory to ensure bulk-imported episodes link to their canonical parent series with a single TMDB lookup and zero duplicate unfound reports.
- Updated library and collection feed stack grouping in `MainViewModel` (`groupFilmsWithStacks`) and stack rendering components (`LibraryListStackCard`, `SpecialsStackedBarCard`) to automatically group all linked episodes sharing the same `parentCanonicalKey` into one collapsible stack card labeled with the series name and sorted strictly by `(seasonNumber ASC, episodeNumber ASC)`.
- Added comprehensive unit tests in `SeriesStackArchitectureTest.kt`.

### Очистка налаштувань імпорту та нейтральний JSON-приклад
- Із `SettingsScreen.kt` прибрано кнопку й діалог «Країна/регіон для масового імпорту» (підтримка `country` на рівні кожного елемента JSON збережена).
- У `BulkImportScreen.kt` оновлено приклад і шаблон промпту без зашитих назв списків (використано нейтральні `"lists": []` / `"lists": ["Назва списку"]`).
- Задокументовано поля `query`, `original_title` (необов'язково), `year` (рік виходу фільму або **старту** серіалу, НЕ окремої серії), `type` (`"movie"`|`”tv”`), `country` (необов'язково), `season`/`episode` (необов'язково), `status`, `lists` (необов'язково).

### Архітектура імпорту серіалів і мультсеріалів та мапінг сутностей
- У `TmdbModels.kt`, `TmdbApiService.kt` і `BulkImportParser.kt` додано `originalLanguage` (з TMDB `original_language`) і `originalTitle` (`original_title`/`originalTitle`).
- У `BulkImportPlanner.kt` додано `BulkImportSeriesGroup`, `groupImportItemsBySeries(plan)` і строгий канонічний ключ батьківського серіалу `($normType|$normTitle|$normCountry[|$year для не-епізодів без country])` — усі TV/епізодні записи групуються **до** запитів у TMDB, а версії з різних країн (наприклад, *The Office US 2005* і *The Office GB 2001*) не змішуються.
- У `BulkImportResolver.kt` додано `resolveSeriesGroup(group)` і каскадний fallback у `resolveSeries` (`hint`, `originalTitleHint`, очищена від дужок назва та `SearchQueryParser.parse(hint).cleanQuery`, кожна спершу з роком, потім без року) для надійного пошуку серіалів на кшталт *The Office (2005)*; підключено у `KinotekaRepository.bulkImport(...)`.
- Оновлено `candidateScore` / `rankTmdbCandidates`: оцінювання за `originCountries`, `originalLanguage`, роком старту серіалу й `originalTitle`; штрафуються іноземні адаптації/ремейки (зокрема `RU`/`ru` без явного запиту `country = "RU"`), пародії, спін-офи, спецвипуски та низькорейтингові клони.
- У `KinotekaRepository.rollbackImportHistoryEntry` об'єднано видалення й відкріплення списків у пакетні операції (`deleteFilms` + `firebaseManager.pushFilmsBatch`).
- Додано unit-тести `BulkImportSeriesArchitectureTest.kt`.

### Анімації видалення та стабільність списків
- У `FranchiseStackComponents.kt` (`LibraryListStackCard`, `InlineImdbCollectionCard`, `SpecialsStackedBarCard`) прибрано конфліктний `.animateContentSize(...)` із зовнішнього `Column`, який отримує `Modifier.animateItem(...)`.
- У `MainLibraryScreen.kt` вимкнено діагональний/горизонтальний `placementSpec` для `LazyVerticalGrid` (`gridItemPlacementSpec = null`), прибрано стрибок `scrollToItem` при пакетному видаленні та уніфіковано `!usesGridLayout` для відновлення скролу при Undo.

### Історія імпорту в «Масовий імпорт»
- Додано `ImportHistoryModels.kt` (`ImportHistoryEntry`, `ImportHistoryRollbackPlan`, `ImportHistoryRollbackPlanner`) із безпечним відкатом партій (збережено незмінним).
- Збереження історії у DataStore (`bulk_import_history_json` у `PreferencesRepository.kt`).
- Спойлер «Історія імпорту» у `BulkImportScreen.kt` згорнутий за замовчуванням, із датою, кількістю елементів і видаленням партії через `AlertDialog`.
- Unit-тести `ImportHistoryRollbackPlannerTest.kt`.

### Шторка «Рекомендації»: стан, розгорнутий режим і точне відновлення скролу
- У `GeminiRecommendationsUiState` (`MainViewModel.kt`) додано `selectedChip`, `scrollFirstVisibleItemIndex`, `scrollFirstVisibleItemScrollOffset`, `wasExpanded` та `reopenOnReturn`.
- У `GeminiAssistantSheet.kt` збережено стан розгорнутої шторки (`sheetState.expand()` при поверненні), переведено контент на `LazyColumn` із `scrollToItem(index, scrollOffset)`, додано плавне `sheetState.hide()` перед переходом у картку фільму, а в `MainLibraryScreen.kt` виправлено race-condition із `wasDetailOverlayOpen`, щоб `reopenOnReturn` спрацьовував строго на переході `true → false` при поверненні назад.
- `BatchCollectionsMenu` залишається компактним і непрозорим (`surfaceContainerHigh`), кнопка «Додати до підбірки» показується лише за наявності результатів і поза завантаженням.
- Unit-тести `RecommendationsUiStateTest.kt`.

### `ACTION_SEND`, розпізнавання Gemini, каскад TMDB/IMDb та імпорт у «Подивитись»
- Заборонено вигадувати `originalTitle` (`null`, якщо відсутня на кадрі), додано парсинг/санітизацію `country` та `cast`, `year` як м'яка підказка.
- `ShareLookupCache.kt` (TTL `4.5s`, SHA-256 байтів та URI).
- Каскад `searchTmdbWithCascadingFallback` (рік + `originalTitle` → fallback без року + `multi`-пошук) і кнопка «Шукати без року / в IMDb» у `ShareReceiverActivity.kt`.
- Дефолтний імпорт рекомендацій у «Подивитись» (`collections = emptyList()`).
- Перевірено збереження авторитетного року TMDB (`movie/1623160`, *En nombre de otro*, 2026) у `ShareLookupCacheTest.kt`.
