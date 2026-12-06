<div align="center">

# <img src="docs/images/logo.png" alt="Кінотека" width="44" height="44" align="absmiddle" /> Кінотека (Kinoteka)

**Android-застосунок для особистого та спільного обліку фільмів, серіалів і мультфільмів із хмарною синхронізацією, пошуком українських онлайн-кінотеатрів, ШІ-імпортом та вбудованими OTA-оновленнями**

[![Версія](https://img.shields.io/badge/%D0%92%D0%B5%D1%80%D1%81%D1%96%D1%8F-v1.2.8-1B64D8?style=for-the-badge)](https://github.com/chuuuk/kinoteka/releases/latest)
[![GitHub Release](https://img.shields.io/github/v/release/chuuuk/kinoteka?style=for-the-badge&label=GitHub%20Releases&color=1E1B3A)](https://github.com/chuuuk/kinoteka/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](#-встановлення-apk)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](#-технологічний-стек-та-архітектура)

<br />

<a href="https://github.com/chuuuk/kinoteka/releases/latest">
  <img src="https://img.shields.io/badge/%E2%AC%87%EF%B8%8F_%D0%97%D0%B0%D0%B2%D0%B0%D0%BD%D1%82%D0%B0%D0%B6%D0%B8%D1%82%D0%B8_%D0%BE%D1%81%D1%82%D0%B0%D0%BD%D0%BD%D1%96%D0%B9_APK-1B64D8?style=for-the-badge&logo=github&logoColor=white" alt="Завантажити останній APK із GitHub Releases" />
</a>

[Ключові можливості](#-ключові-можливості) •
[Галерея екранів](#-галерея-екранів) •
[Встановлення APK](#-встановлення-apk) •
[Стек та архітектура](#-технологічний-стек-та-архітектура) •
[Налаштування та збірка](#-налаштування-та-локальна-збірка)

</div>

---

## ✨ Ключові можливості

- 🎬 **Інтеграція з TMDB та рейтингами IMDb:**
  - Двомовний (`uk-UA` + `en-US`) пошук по власній бібліотеці та базі **TMDB / IMDb** із підтримкою оригінальних назв, розумним вилученням року з запиту (`it 1990`, `воно 1990`), постерами високої роздільної здатності, українськими описами, офіційними рейтингами IMDb, жанрами, тривалістю, кількістю сезонів, трейлерами на YouTube і повноекранним переглядачем постерів із pinch-to-zoom.
  - Автоматичне групування частин кіносерій у хронологічні **стеки франшиз** (`Серія · N` у списку та бейдж `×N` із рейтингом і роком першої стрічки на «Полиці»).
- 🔥 **Обране «Бажане», режими «Список» / «Полиця» та гнучкі фільтри:**
  - Позначка **«Бажане»** (вогник) у режимах «Список» і «Полиця», на детальній картці, у пошуку IMDb, у шторці імпорту та у спливаючому банері підтвердження додавання.
  - Потужна панель **«Сортування та фільтри»**: фільтр «Бажане», категорії (фільми, серіали, мультфільми), **режим виключення** жанрів/країн/років (`−N`), мінімальний рейтинг IMDb, синхронізація фільтрів із результатами IMDb та режим **«Не в бібліотеці»** (TMDB Search + Discover).
- 🎨 **Симетрична сітка 3×3 тем і палітр:**
  - 9 варіантів оформлення: `Блакитна`, `Синя`, `Лавандова`, `Смарагдова`, `Бургунді`, `Темна`, `AMOLED`, `Як у системи` (з двоколірним Light | Dark прев'ю) та `Власний колір`.
- 🗂️ **Повне керування вкладками та ізольована синхронізація Firebase:**
  - Сувора ізоляція даних по акаунтах у **Cloud Firestore** (`users/{uid}/films`, `users/{uid}/lists`) та спільні добірки з друзями (`shared_lists/{listId}`) із real-time синхронізацією за email і UID, перейменуванням на місці без дублікатів та матрицею контактів адміністратора.
  - Вільне перетягування всіх вкладок (включно з системними), вибір головної вкладки при запуску, перейменування вкладок і режим масового редагування (**«Редагувати»**).
- 🇺🇦 **Пошук українських онлайн-кінотеатрів («Де подивитись»):**
  - Опційний перемикач у **Налаштування → Джерела** (вимкнений за замовчуванням).
  - Паралельний пошук стрічок і серіалів на **UASerials**, **Eneyida**, **UAKino** та **Kinoukr** із прямими посиланнями або коректним резервним переходом на пошук сайту.
- 🤖 **ШІ-імпорт, Помічник і Рекомендації Gemini:**
  - Імпорт фільмів і серіалів через системне меню Android **«Поділитися»** зі скриншоту, тексту чи посилання з двомовним пошуком IMDb, розпізнаванням списку назв і вибором «Бажане» перед збереженням.
  - Кнопка **✨** всередині рядка пошуку відкриває єдині **«Рекомендації Gemini»** (із динамічними контекстними чіпами та 2-рівневими картками «У вашій бібліотеці» + пунктирними «З бази IMDb»); дії **«✨ Наповнити»** та **«✨ Автосортувати»** доступні в контекстному меню вкладок.
  - Пошук за описом сюжету (**«✨ Знайти за сюжетом»**), кешовані **ШІ вайб-теги** на картці фільму, хронологічний блок **«Порядок перегляду»** для багаточастинних франшиз, персональна оцінка смаку **«✨ Чи підійде мені?»** (від 15 переглянутих стрічок із вердиктом «Рекомендую» / «Під настрій» / «Не рекомендую») і переклад англомовних описів українською.
  - **Актуально у v1.2.8:** відновлено права `shared_lists` у Firestore і додано помітні бейджі **«Спільне»** + попередження перед видаленням зі спільних списків; покращено верстку детальної картки (2 однорядкові лінії метаданих, горизонтальні ШІ вайб-теги на всю ширину під постером, окрема 1-тап кнопка **«Бажане»** у верхній панелі); перенесено прийом команд Android TV у постійний фоновий `TvListenerService` (`START_STICKY` + `BootReceiver` + кнопка «Вимкнути оптимізацію батареї» в `kinoteka-tv-1.2.8.apk`) та додано автопошук прямого посилання плагіна перед відправкою на TV («Пошук посилання...»). Основна модель Gemini — `gemini-3.5-flash-lite` із fallback-ланцюжком `gemini-3.5-flash` → `gemini-2.5-flash-lite`.
- 🔔 **Сповіщення, прем'єри, нові серії та OTA-оновлення:**
  - Рекомендації фільмів між користувачами, система подяк, пріоритетні сповіщення про релізи «Бажане», посерійні сповіщення для серіалів із потижневим виходом серій, розклад **«Не турбувати»** та тихі сповіщення.
  - Тиха перевірка OTA-оновлень при запуску (через Firebase Hosting `version.json` із cache-busting і резервний **GitHub Releases API** `chuuuk/kinoteka`), завантаження APK із прогресом та пряме встановлення через `FileProvider`.

---

## 📸 Галерея екранів

<p align="center">
  <img src="assets/screenshots/01_home.png" alt="Головний екран Кінотеки у режимі «Список» із постерами, рейтингами IMDb, стеком серії та позначками «Бажане»" width="260" />
  <img src="assets/screenshots/02_details.png" alt="Детальна картка фільму з постером, рейтингом IMDb, жанрами, описом та кнопкою «Де подивитись»" width="260" />
  <img src="assets/screenshots/03_shelf.png" alt="Режим «Полиця» із сіткою постерів, стеком серії ×2 та індикаторами перегляду й «Бажане»" width="260" />
</p>

<p align="center">
  <img src="assets/screenshots/04_filters.png" alt="Панель «Сортування та фільтри» з чіпом «Бажане», категоріями, випадаючими фільтрами та пошуком «Не в бібліотеці»" width="260" />
  <img src="assets/screenshots/05_settings.png" alt="Екран налаштувань із вибором 7 тем оформлення (включно з Темною та AMOLED), власного кольору та параметрів відображення" width="260" />
</p>

---

## 📲 Встановлення APK

1. Перейдіть на сторінку **[GitHub Releases](https://github.com/chuuuk/kinoteka/releases/latest)** та завантажте останній файл **`kinoteka-*.apk`**.
2. Відкрийте завантажений `.apk` на Android-пристрої (**Android 8.0 / API 26** або новіше).
3. Якщо система запитає дозвіл — увімкніть **«Встановлення невідомих застосунків»** для браузера або файлового менеджера та підтвердіть встановлення.
4. Увійдіть у свій акаунт Firebase (або імпортуйте конфіг прямо з екрана входу) — ваша бібліотека й списки синхронізуються автоматично.

> [!TIP]
> **Подальші оновлення** працюють прямо всередині застосунку: під час запуску або через **Налаштування → Перевірити оновлення** Кінотека перевіряє останній реліз у GitHub Releases (`chuuuk/kinoteka`) та встановлює новий APK в один дотик.

---

## 🏗️ Технологічний стек та архітектура

Застосунок побудовано на **Kotlin** та **Jetpack Compose (Material 3)** із реактивним потоком даних `StateFlow` / `Flow` та offline-first кешуванням у **Room**:

- **UI та навігація:** Jetpack Compose, Material 3, Navigation Compose, `HorizontalPager`, Coil (кешування постерів).
- **Локальне сховище:** Room (`AppDatabase` з інкрементальними міграціями), DataStore Preferences (`UserPreferences`).
- **Хмара та синхронізація:** Firebase Authentication (Email/Password), Cloud Firestore (реалтайм-слухачі особистої бібліотеки, спільних списків і сповіщень), Firebase Hosting (резервний OTA-маніфест).
- **Мережа та ШІ:** OkHttp, Jsoup (пошук українських онлайн-кінотеатрів), TMDB API v3, OMDb API, Google Gemini API.
- **Фонові задачі:** WorkManager (`NotificationPollWorker`, `ReleaseCheckWorker`), AlarmManager (`NotificationAlarmScheduler`).

```text
app/src/main/java/ua/kinoteka/app/
├── data/
│   ├── local/        # Room Entity, DAO, AppDatabase та міграції
│   ├── model/        # Доменні моделі (TMDB, сповіщення, теми, категорії)
│   ├── preferences/  # DataStore UserPreferences & PreferencesRepository
│   ├── remote/       # FirebaseManager, TmdbApi, OmdbApi, GeminiApi, WhereToWatch
│   └── repository/   # Єдиний KinotekaRepository (merge Room + Firestore)
├── ui/
│   ├── components/   # Картки, фільтри, вкладки, банери дій, стеки серій, шторки
│   ├── screens/      # MainLibrary, FilmDetailPager, Genre, TmdbSearch, Settings, Engineering
│   ├── theme/        # 7 тем + динамічний власний акцентний колір
│   └── viewmodel/    # MainViewModel
├── util/             # OtaUpdateManager, NotificationHelper, BackupManager, Formatters
└── worker/           # Фонові воркери та планувальник сповіщень/релізів
```

---

## 🛠️ Налаштування та локальна збірка

Для локальної збірки потрібні **JDK 17** та **Android SDK** (`compileSdk 35`, `minSdk 26`).

### 1. Конфігурація `local.properties`

Створіть або доповніть файл `local.properties` у корені проєкту (файл виключено з Git у `.gitignore`). Gradle автоматично зчитує ці властивості (або однойменні змінні середовища) у `BuildConfig`:

```properties
sdk.dir=C\:\\Users\\YOUR_USER\\AppData\\Local\\Android\\Sdk

# Обов'язково для пошуку фільмів/серіалів (https://www.themoviedb.org/settings/api)
TMDB_API_KEY=YOUR_TMDB_API_KEY

# Опційно: офіційні рейтинги IMDb (https://www.omdbapi.com/apikey.aspx)
OMDB_API_KEY=YOUR_OMDB_API_KEY

# Опційно: розпізнавання скриншотів/тексту, переклад і Помічник Gemini (https://aistudio.google.com/apikey)
GEMINI_API_KEY=YOUR_GEMINI_API_KEY

# Опційно: email адміністратора для панелі «Керування користувачами»
ADMIN_EMAIL=admin@example.com
```

> [!NOTE]
> Усі API-ключі також можна задати або перевизначити безпосередньо всередині застосунку в **Налаштування → API-ключі** (або імпортувати єдиним файлом конфігурації).

### 2. Налаштування Firebase (`google-services.json`)

1. Створіть проєкт у [Firebase Console](https://console.firebase.google.com/) та додайте Android-застосунок з `applicationId`:
   ```text
   ua.kinoteka.app
   ```
2. Завантажте `google-services.json` і збережіть його у `app/google-services.json` (ігнорується Git).
3. Увімкніть сервіси Firebase, які використовує застосунок:
   - **Firebase Authentication** — провайдер *Email/Password*;
   - **Cloud Firestore** — бази колекцій `users/{uid}/films`, `users/{uid}/lists`, `shared_lists`, `notifications`, `app_config`.

*(За потреби до іншого проєкту Firebase можна підключитися прямо в застосунку через **Вхід → Власний Firebase** або універсальний імпорт конфігу.)*

### 3. Команди збірки

**Windows (PowerShell):**
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
```

**macOS / Linux:**
```bash
./gradlew assembleDebug
```

### 4. Підписана релізна збірка (`assembleRelease`)

Створіть локальний файл `keystore.properties` у корені проєкту (ігнорується Git) або передайте відповідні змінні середовища:

```properties
KEYSTORE_FILE=kinoteka-release.jks
KEYSTORE_PASSWORD=YOUR_KEYSTORE_PASSWORD
KEY_ALIAS=kinoteka
KEY_PASSWORD=YOUR_KEY_PASSWORD
```

Після цього виконайте:
```bash
./gradlew assembleRelease
```
Зібраний APK автоматично експортується у `apk/kinoteka-<версія>.apk`.

---

## 📄 Дані та відмова від відповідальності

- Метадані, постери та інформація про релізи надаються **TMDB** та **OMDb** (цей продукт використовує TMDB API, але не схвалений і не сертифікований TMDB).
- Файли локальних ключів (`local.properties`, `google-services.json`, `keystore.properties`, `.env*`, `*.jks`) ніколи не включаються у репозиторій.
