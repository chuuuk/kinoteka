<div align="center">

<img src="docs/images/logo.png" width="112" alt="Логотип Кінотека" />

# Кінотека

**Сучасний Android-застосунок для особистого та спільного обліку фільмів і серіалів із хмарною синхронізацією, гнучким керуванням вкладками, нагадуваннями про релізи та вбудованими OTA-оновленнями.**

[![Версія релізу](https://img.shields.io/badge/release-v1.1.8-1B64D8?style=flat-square&logo=github)](https://github.com/chuuuk/kinoteka-releases/releases/latest)
[![Платформа](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?style=flat-square&logo=android&logoColor=white)](#встановлення-apk)
[![Стек](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](#технологічний-стек)

[Завантажити останній APK](https://github.com/chuuuk/kinoteka-releases/releases/latest) · [Усі релізи](https://github.com/chuuuk/kinoteka-releases/releases) · [Налаштування розробки](#налаштування-та-конфігурація)

</div>

---

## Основні можливості

- **Особиста та спільна бібліотека (Cloud Firestore):**
  - Повне керування всіма вкладками (системними та власними): вільна зміна порядку, вибір головної вкладки при запуску, створення спільних добірок із вибірковим доступом і єдине скидання локальних налаштувань.
  - **Керування видимістю користувачів для адміністратора:** панель «Керування користувачами» дозволяє попередньо додавати користувачів за email та індивідуально налаштовувати, кого кожен акаунт бачить і з ким може ділитися списками (`allowedContacts`).
  - Перегляд у режимах **«Список»** (із налаштуванням щільності, кнопкою «Бажане» 🔥 та плавним прокручуванням довгих назв) і **«Полиця»** (2–4 колонки), швидкий перегляд за довгим натисканням, швидкий скрол, режим редагування вкладки (перейменування + пакетні дії) та стеки франшиз із хронологічним сортуванням.
- **Єдиний пошук, розумні фільтри та метадані:**
  - Миттєвий пошук у власній бібліотеці з автоматичним дозавантаженням результатів (постери, рейтинги IMDb, жанри, тривалість, сезони, трейлери, переклад описів).
  - Фільтрація за **«Бажане» (🔥)**, категорією, жанром, країною, роком, рейтингом IMDb (включно з **режимом виключення** жанрів/країн/років із червоною підсвіткою та автозгортанням панелі при прокрутці), режим «Не в бібліотеці» й масовий імпорт із тексту, посилань і скриншотів через Gemini з миттєвою позначкою «Бажане».
- **Пошук українських онлайн-кінотеатрів («Де подивитись»):**
  - Опційний перемикач у розділі **Налаштування → Джерела** (вимкнений за замовчуванням).
  - Паралельний пошук стрічок і серіалів на **UASerials**, **Eneyida**, **UAKino** та **Kinoukr** із прямими посиланнями або резервним переходом на пошук сайту.
- **Сповіщення та нагадування про релізи:**
  - Рекомендації фільмів між користувачами, система подяк, режим «Не турбувати» з розкладом і тихими сповіщеннями.
  - Автоматичне відстеження світових та цифрових прем'єр для стрічок у вкладці «Подивитись».
- **Вбудовані OTA-оновлення:**
  - Автоматична перевірка нових версій через GitHub Releases API (із семантичним порівнянням версій та резервним маніфестом), ручна кнопка **«Перевірити оновлення»** в Налаштуваннях, завантаження APK із прогресом та коректний запуск системного інсталятора через `FileProvider`.

---

## Встановлення APK

1. Відкрийте сторінку [останнього релізу на GitHub Releases](https://github.com/chuuuk/kinoteka-releases/releases/latest).
2. Завантажте файл `kinoteka-<версія>.apk` на свій Android-пристрій (Android 8.0 / API 26 або новіший).
3. Відкрийте завантажений `.apk` та за потреби дозвольте встановлення застосунків із цього джерела в системних налаштуваннях Android.
4. Після встановлення нові версії можна отримувати автоматично всередині застосунку або через **Налаштування → Перевірити оновлення**.

> Знімки екрана та візуальні матеріали зберігаються у теці [`docs/images/`](docs/images/).

---

## Технологічний стек

- **Мова та UI:** Kotlin, Jetpack Compose, Material 3
- **Локальне сховище та налаштування:** Room, DataStore Preferences
- **Хмара та синхронізація:** Firebase Authentication, Cloud Firestore, Firebase Hosting (резервний OTA-маніфест)
- **Мережа та парсинг:** OkHttp, Jsoup, Coil (зображення)
- **Фонові завдання:** WorkManager, AlarmManager

---

## Налаштування та конфігурація

### 1. API-ключі метаданих фільмів та ШІ

У `app/build.gradle.kts` застосунок зчитує ключі з файлу `local.properties` (або зі змінних середовища) у `BuildConfig`:

| Властивість у `local.properties` | Константа `BuildConfig` | Призначення | Де отримати безкоштовний ключ |
| --- | --- | --- | --- |
| `TMDB_API_KEY` | `DEFAULT_TMDB_API_KEY` | Пошук фільмів і серіалів, постери, описи українською, колекції, дати релізів, трейлери | [themoviedb.org/settings/api](https://www.themoviedb.org/settings/api) (API Key v3 або Read Access Token) |
| `OMDB_API_KEY` | `DEFAULT_OMDB_API_KEY` | Офіційні рейтинги IMDb | [omdbapi.com/apikey.aspx](https://www.omdbapi.com/apikey.aspx) (тариф `FREE`) |
| `GEMINI_API_KEY` | `DEFAULT_GEMINI_API_KEY` | Імпорт зі скриншотів/тексту/посилань, переклад описів, Помічник Gemini | [aistudio.google.com/apikey](https://aistudio.google.com/apikey) |

Створіть або доповніть `local.properties` у корені проєкту (файл виключено в `.gitignore`):

```properties
sdk.dir=C\:\\Users\\YOUR_USER\\AppData\\Local\\Android\\Sdk

TMDB_API_KEY=YOUR_TMDB_API_KEY_HERE
OMDB_API_KEY=YOUR_OMDB_API_KEY_HERE
GEMINI_API_KEY=YOUR_GEMINI_API_KEY_HERE
```

Для підпису релізної збірки створіть локальний файл `keystore.properties` (також у `.gitignore`):

```properties
KEYSTORE_FILE=kinoteka-release.jks
KEYSTORE_PASSWORD=YOUR_KEYSTORE_PASSWORD
KEY_ALIAS=YOUR_KEY_ALIAS
KEY_PASSWORD=YOUR_KEY_PASSWORD
```

> Ключі API також можна задати безпосередньо в застосунку в розділі **Налаштування → API-ключі**.

### 2. Налаштування Firebase

1. Створіть новий проєкт у [Firebase Console](https://console.firebase.google.com/).
2. Додайте Android-застосунок із фактичним `applicationId`:
   ```text
   ua.kinoteka.app
   ```
3. Завантажте `google-services.json` та покладіть його в `app/google-services.json`.
   - Також застосунок підтримує підключення до будь-якого власного Firebase-проєкту на льоту через **Налаштування → Акаунт → Імпортувати конфіг (.txt / .json)** або **Свій Firebase**.
4. Увімкніть лише ті сервіси Firebase, які реально використовуються в кодовій базі:
   - **Firebase Authentication** — вхід користувачів.
   - **Cloud Firestore** — зберігання бібліотек (`users/{uid}/films`, `users/{uid}/lists`), спільних списків (`shared_lists`), сповіщень (`notifications`) та спільних ключів (`app_config`).
   - **Firebase Hosting** *(необов'язково)* — роздача резервного `version.json` для OTA.
5. У **Firestore Database → Rules** налаштуйте базові правила безпеки для автентифікованих користувачів:
   ```javascript
   rules_version = '2';
   service cloud.firestore {
     match /databases/{database}/documents {
       match /{document=**} {
         allow read, write: if request.auth != null;
       }
     }
   }
   ```

### 3. Налаштування автентифікації (входу)

Застосунок використовує виключно провайдер **Email/Password** (`signInWithEmailAndPassword`). Google Sign-In та анонімний вхід не використовуються, тому налаштування SHA-1 не потрібне.

1. У Firebase Console перейдіть до **Authentication → Sign-in method**.
2. Увімкніть провайдер **Email/Password** (без Email link).
3. Створіть облікові записи у **Authentication → Users** (або попередньо додайте їх через панель адміністратора в застосунку).

### 4. Безпека та `.gitignore`

У `.gitignore` проєкту виключено всі чутливі файли та збіркові артефакти:
- `/apk/`, `local.properties`, `app/google-services.json`, `google-services.json`
- усі файли ключів підпису (`*.jks`, `*.keystore`, `*.p12`, `*.pem`, `*.pk8`, `*.key`)
- файли секретів (`keystore.properties`, `signing.properties`, `secrets.properties`, `.env*`)

> **Важливо:** ніколи не комітьте реальні API-ключі, токени доступу, keystore-файли, паролі або `google-services.json` до репозиторію.

---

## Релізний процес та OTA

Стандартизований покроковий процес випуску нової версії описано у [`.agent/workflows/release.md`](.agent/workflows/release.md):
1. Оновлення `versionCode` та `versionName` у `app/build.gradle.kts` та історії змін у `EngineeringScreen.kt`.
2. Прогін тестів (`./gradlew testDebugUnitTest`) та збірка підписаного APK (`./gradlew assembleRelease` → `apk/kinoteka-<versionName>.apk`).
3. Оновлення бейджа версії у `README.md`, коміт і пуш у `origin/main`.
4. Публікація релізу з прикріпленим APK у GitHub Releases (`gh release create` або `.\scripts\deploy_ota.ps1`) зі структурованим описом змін українською.
