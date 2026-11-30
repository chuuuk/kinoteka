---
description: Standardized release workflow for Кінотека — version bump, tests, signed APK build, README badge update, Git push, and GitHub Release publish
---

# Релізний процес «Кінотека»

Виконуйте кроки послідовно для випуску нової версії `<versionName>` (наприклад, `1.1.6`) із кодом `<versionCode>` (`поточний + 1`).

## 1. Підготовка версії та історії змін
1. Відкрийте `app/build.gradle.kts` та оновіть у блоці `defaultConfig`:
   - `versionCode = <versionCode>` (на 1 більше за попереднє значення)
   - `versionName = "<versionName>"`
2. Додайте запис нової версії `<versionName>` угору історії змін у `app/src/main/java/ua/kinoteka/app/ui/screens/EngineeringScreen.kt`.
3. Оновіть текст `$Changelog` за замовчуванням у `scripts/deploy_ota.ps1`.

## 2. Перевірка безпеки перед збіркою
Переконайтеся, що жоден секрет, keystore або APK не відстежується Git:
```powershell
git status --short
```
Файли `local.properties`, `keystore.properties`, `*.jks`, `google-services.json`, `.env*` та `apk/*.apk` мають залишатися поза індексом Git.

## 3. Тести та релізна збірка APK
1. Запустіть юніт-тести:
   ```powershell
   ./gradlew testDebugUnitTest
   ```
2. Зберіть підписаний релізний APK (задача `exportReleaseApk` автоматично збереже файл у `apk/kinoteka-<versionName>.apk`):
   ```powershell
   ./gradlew assembleRelease
   ```
3. Перевірте маніфест та підпис APK Signature Scheme v2:
   ```powershell
   aapt2 dump badging apk/kinoteka-<versionName>.apk
   apksigner verify --verbose apk/kinoteka-<versionName>.apk
   ```

## 4. Оновлення бейджа версії у `README.md`
Оновіть бейдж версії у `README.md`:
- Замініть `release-v<попередня_версія>` на `release-v<versionName>` у рядку shields.io бейджа.

## 5. Коміт та пуш у `origin`
```powershell
git add -A
git commit -m "release: v<versionName>"
git push origin main
```

## 6. Публікація релізу в GitHub Releases (з прикріпленим APK)
Створіть реліз із прикріпленим `apk/kinoteka-<versionName>.apk` та структурованими українськими примітками до релізу:

```powershell
gh release create "v<versionName>" "apk/kinoteka-<versionName>.apk" `
  --repo chuuuk/kinoteka-releases `
  --title "Кінотека v<versionName>" `
  --notes @"
## ✨ Нове
- Опис нових можливостей

## 🛠 Виправлення
- Опис виправлених помилок

## ⚡ Покращення
- Опис оптимізацій та UX-покращень
"@
```

*(За потреби синхронізації резервного OTA-маніфесту на Firebase Hosting додатково виконайте `.\scripts\deploy_ota.ps1`.)*

## 7. Післярелізна перевірка
1. Переконайтеся, що `GET https://api.github.com/repos/chuuuk/kinoteka-releases/releases/latest` повертає `tag_name: "v<versionName>"` та активний `.apk` асет.
2. Перевірте кнопку **«Перевірити оновлення»** у Налаштуваннях попередньої версії застосунку на Android-пристрої.
