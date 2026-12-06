param(
    [string]$VersionName = "",
    [int]$VersionCode = 0,
    [string]$Changelog = "",
    [string]$ReleasesRepo = "kinoteka",
    [switch]$PrepareOnly
)

$ErrorActionPreference = "Stop"
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$RepoRoot = Split-Path -Parent $PSScriptRoot
$GradleFile = Join-Path $RepoRoot "app\build.gradle.kts"
$EnvOtaFile = Join-Path $RepoRoot ".env.ota"
$ApkDir = Join-Path $RepoRoot "apk"
$PublicDir = Join-Path $RepoRoot "hosting\public"

# 1. Resolve versionName & versionCode from app/build.gradle.kts if not passed explicitly
if ([string]::IsNullOrWhiteSpace($VersionName)) {
    $mName = Select-String -Path $GradleFile -Pattern 'versionName\s*=\s*"([^"]+)"' | Select-Object -First 1
    if ($mName) { $VersionName = $mName.Matches[0].Groups[1].Value }
}
if ($VersionCode -le 0) {
    $mCode = Select-String -Path $GradleFile -Pattern 'versionCode\s*=\s*(\d+)' | Select-Object -First 1
    if ($mCode) { $VersionCode = [int]$mCode.Matches[0].Groups[1].Value }
}
if ([string]::IsNullOrWhiteSpace($VersionName) -or $VersionCode -le 0) {
    throw "Failed to resolve versionName/versionCode from app/build.gradle.kts"
}

$ApkFileName = "kinoteka-$VersionName.apk"
$SourceApk = Join-Path $ApkDir $ApkFileName
if (-not (Test-Path $SourceApk)) {
    throw "APK not found: $SourceApk. Build release APK first (.\gradlew.bat assembleRelease)."
}
$ApkSize = (Get-Item $SourceApk).Length

# 2. Load GitHub credentials from .env.ota
if (-not (Test-Path $EnvOtaFile)) {
    throw "Missing $EnvOtaFile. Create it with GITHUB_USER and GITHUB_TOKEN."
}
$EnvMap = @{}
Get-Content -Path $EnvOtaFile -Encoding UTF8 | ForEach-Object {
    if ($_ -match '^\s*([^#=]+?)\s*=\s*(.+?)\s*$') {
        $EnvMap[$matches[1].Trim()] = $matches[2].Trim()
    }
}
$GitHubUser = $EnvMap["GITHUB_USER"]
$GitHubToken = $EnvMap["GITHUB_TOKEN"]
if ([string]::IsNullOrWhiteSpace($GitHubUser) -or [string]::IsNullOrWhiteSpace($GitHubToken)) {
    throw "GITHUB_USER or GITHUB_TOKEN is missing in $EnvOtaFile"
}

$TagName = "v$VersionName"
$DirectApkUrl = "https://github.com/$GitHubUser/$ReleasesRepo/releases/download/$TagName/$ApkFileName"
$TvApkFileName = "kinoteka-tv-$VersionName.apk"
$SourceTvApkPath = Join-Path $ApkDir $TvApkFileName
$ExistingVersionJsonPath = Join-Path $PublicDir "version.json"
$DirectTvApkUrl = ""
if (Test-Path $SourceTvApkPath) {
    $DirectTvApkUrl = "https://github.com/$GitHubUser/$ReleasesRepo/releases/download/$TagName/$TvApkFileName"
} elseif (Test-Path $ExistingVersionJsonPath) {
    try {
        $prevJson = Get-Content -Path $ExistingVersionJsonPath -Raw -Encoding UTF8 | ConvertFrom-Json
        if ($prevJson.tvApkUrl) { $DirectTvApkUrl = [string]$prevJson.tvApkUrl }
    } catch { }
}
if ([string]::IsNullOrWhiteSpace($DirectTvApkUrl)) {
    $DirectTvApkUrl = "https://github.com/$GitHubUser/$ReleasesRepo/releases/download/$TagName/$TvApkFileName"
}

if ([string]::IsNullOrWhiteSpace($Changelog)) {
    $Changelog = "## ✨ Нове у v1.3.0`n• Спрощено запуск на Android TV через шторку «Де подивитись»: прибрано окрему кнопку «Відкрити на TV» на картці деталей і в швидкому перегляді, відновлено повноширинну кнопку «Де подивитись?», а кожне джерело (UASerials, Eneyida, UAKino, Kinoukr) надсилає прямий URL у CloudStream із галочкою підтвердження та підказкою «Відправлено на TV: <провайдер>».`n• Оновлено Кінотека TV (v1.3.0): прямий запуск українських плагінів CloudStream (com.lagradost.cloudstream3) через ACTION_VIEW із перевіркою queryIntentActivities та резервним відкриттям CloudStream із копіюванням назви.`n• Додано віддалені діагностичні логи Android TV (TvRemoteLogger, 40 останніх подій у Firestore) та кнопку «Логи ТБ» у Налаштування → Джерела → Відкрити на TV із переглядом у реальному часі, оновленням, очищенням і копіюванням."
}

# 3. Prepare hosting/public (strictly JSON-only, never .apk to remain Spark-plan compatible)
if (-not (Test-Path $PublicDir)) {
    New-Item -ItemType Directory -Path $PublicDir -Force | Out-Null
}
Get-ChildItem -Path $PublicDir -Filter "*.apk" -ErrorAction SilentlyContinue | ForEach-Object {
    Remove-Item $_.FullName -Force
}

$VersionJsonObj = [ordered]@{
    versionCode = $VersionCode
    versionName = $VersionName
    apkUrl      = $DirectApkUrl
    tvApkUrl    = $DirectTvApkUrl
    changelog   = $Changelog
}
$VersionJsonPath = Join-Path $PublicDir "version.json"
$VersionJsonText = $VersionJsonObj | ConvertTo-Json -Depth 4
[System.IO.File]::WriteAllText($VersionJsonPath, $VersionJsonText, (New-Object System.Text.UTF8Encoding($false)))

Write-Host "Prepared OTA metadata in $PublicDir :"
Write-Host "  - version.json (versionCode=$VersionCode, versionName=$VersionName)"
Write-Host "  - apkUrl=$DirectApkUrl"
Write-Host "  - tvApkUrl=$DirectTvApkUrl"
Write-Host "  - local APK: $SourceApk ($ApkSize bytes)"

if ($PrepareOnly) {
    Write-Host "PrepareOnly specified — skipping GitHub Release upload and Firebase Hosting deploy."
    exit 0
}

# 4. Create or replace GitHub Release in $GitHubUser/$ReleasesRepo and upload APK asset
$GhHeaders = @{
    "Authorization"        = "Bearer $GitHubToken"
    "Accept"               = "application/vnd.github+json"
    "X-GitHub-Api-Version" = "2022-11-28"
    "User-Agent"           = "kinoteka-deploy-ota"
}
$RepoApiBase = "https://api.github.com/repos/$GitHubUser/$ReleasesRepo"

Write-Host "Publishing GitHub Release $TagName in $GitHubUser/$ReleasesRepo ..."
$ExistingRelease = $null
try {
    $ExistingRelease = Invoke-RestMethod -Uri "$RepoApiBase/releases/tags/$TagName" -Headers $GhHeaders -Method Get
} catch {
    $ExistingRelease = $null
}

if ($ExistingRelease -ne $null) {
    Write-Host "Release $TagName already exists (id=$($ExistingRelease.id)) — replacing..."
    Invoke-RestMethod -Uri "$RepoApiBase/releases/$($ExistingRelease.id)" -Headers $GhHeaders -Method Delete | Out-Null
    try {
        Invoke-RestMethod -Uri "$RepoApiBase/git/refs/tags/$TagName" -Headers $GhHeaders -Method Delete | Out-Null
    } catch {
        # Tag ref may already be gone
    }
}

$CreateReleaseBody = @{
    tag_name   = $TagName
    name       = "Кінотека $TagName"
    body       = $Changelog
    draft      = $false
    prerelease = $false
} | ConvertTo-Json -Depth 4

$Release = Invoke-RestMethod `
    -Uri "$RepoApiBase/releases" `
    -Headers $GhHeaders `
    -Method Post `
    -Body ([System.Text.Encoding]::UTF8.GetBytes($CreateReleaseBody)) `
    -ContentType "application/json; charset=utf-8"

$UploadBaseUrl = ($Release.upload_url -replace '\{\?name,label\}$', '')
$EncodedAssetName = [Uri]::EscapeDataString($ApkFileName)
$UploadUrl = "${UploadBaseUrl}?name=$EncodedAssetName"

Write-Host "Uploading $ApkFileName ($ApkSize bytes) to GitHub Release $TagName ..."
$UploadResult = Invoke-RestMethod `
    -Uri $UploadUrl `
    -Headers $GhHeaders `
    -Method Post `
    -InFile $SourceApk `
    -ContentType "application/vnd.android.package-archive"

if ($UploadResult.browser_download_url) {
    Write-Host "Uploaded APK asset: $($UploadResult.browser_download_url) ($($UploadResult.size) bytes)"
}

$TvApkFileName = "kinoteka-tv-$VersionName.apk"
$SourceTvApk = Join-Path $ApkDir $TvApkFileName
if (Test-Path $SourceTvApk) {
    $TvApkSize = (Get-Item $SourceTvApk).Length
    $EncodedTvAssetName = [Uri]::EscapeDataString($TvApkFileName)
    $TvUploadUrl = "${UploadBaseUrl}?name=$EncodedTvAssetName"
    Write-Host "Uploading companion TV APK $TvApkFileName ($TvApkSize bytes) to GitHub Release $TagName ..."
    $TvUploadResult = Invoke-RestMethod `
        -Uri $TvUploadUrl `
        -Headers $GhHeaders `
        -Method Post `
        -InFile $SourceTvApk `
        -ContentType "application/vnd.android.package-archive"
    if ($TvUploadResult.browser_download_url) {
        Write-Host "Uploaded TV APK asset: $($TvUploadResult.browser_download_url) ($($TvUploadResult.size) bytes)"
    }
}

# 5. Deploy version.json to Firebase Hosting via globally installed firebase.cmd / firebase on PATH
$FirebaseCmd = (Get-Command firebase.cmd -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source)
if (-not $FirebaseCmd) {
    $NpmFirebase = Join-Path $env:APPDATA "npm\firebase.cmd"
    if (Test-Path $NpmFirebase) {
        $FirebaseCmd = $NpmFirebase
    }
}
if (-not $FirebaseCmd) {
    $FirebaseCmd = (Get-Command firebase -ErrorAction SilentlyContinue |
        Where-Object { $_.Source -notlike "*\tools\firebase.exe" } |
        Select-Object -First 1 -ExpandProperty Source)
}
if (-not $FirebaseCmd) {
    throw "Global Firebase CLI (firebase.cmd) not found in PATH or $env:APPDATA\npm\firebase.cmd. Install via: npm install -g firebase-tools"
}

Push-Location $RepoRoot
try {
    Write-Host "Deploying version.json to Firebase Hosting via $FirebaseCmd ..."
    & $FirebaseCmd deploy --only hosting --project kinoteka-5e471
    if ($LASTEXITCODE -ne 0) {
        throw "firebase deploy exited with code $LASTEXITCODE. If not authenticated, run: `"$FirebaseCmd`" login"
    }
} finally {
    Pop-Location
}

Write-Host "OTA deploy complete for $TagName!"
