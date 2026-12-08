# Bdzilnik CRM — встановлення всього потрібного для збірки та запуску на новому ПК (Windows 10/11).
# Запуск (з папки проєкту):  powershell -ExecutionPolicy Bypass -File setup.ps1
# Параметри:
#   -NoStudio     не ставити Android Studio (лише JDK + SDK + емулятор, збірка з консолі)
#   -NoEmulator   не ставити емулятор і образ системи (якщо буде реальний телефон)
#   -Run          після збірки запустити емулятор і встановити застосунок
param([switch]$NoStudio, [switch]$NoEmulator, [switch]$Run)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$Root = Split-Path -Parent $MyInvocation.MyCommand.Path
function Step($t) { Write-Host "`n=== $t ===" -ForegroundColor Green }
function Info($t) { Write-Host "  $t" -ForegroundColor Gray }

# ---------- 1. JDK 21 ----------
Step '1/6  JDK 21'
function Find-Jdk {
    $c = @()
    if ($env:JAVA_HOME) { $c += $env:JAVA_HOME }
    $c += Get-ChildItem 'C:\Program Files\Microsoft', 'C:\Program Files\Eclipse Adoptium', 'C:\Program Files\Java' -Directory -ErrorAction SilentlyContinue |
          Where-Object { $_.Name -match 'jdk-?(17|21)' } | Sort-Object Name -Descending | ForEach-Object FullName
    $c += 'C:\AndroidJdk21'
    $c += 'C:\Program Files\Android\Android Studio\jbr'
    $c += 'C:\AndroidStudio\jbr'
    foreach ($p in $c) { if ($p -and (Test-Path "$p\bin\java.exe")) { return $p } }
    return $null
}
$Jdk = Find-Jdk
if (-not $Jdk) {
    if (-not (Get-Command winget -ErrorAction SilentlyContinue)) { throw 'Немає winget. Оновіть "App Installer" з Microsoft Store і запустіть скрипт знову.' }
    Info 'Встановлюю Microsoft OpenJDK 21 через winget...'
    winget install -e --id Microsoft.OpenJDK.21 --silent --accept-package-agreements --accept-source-agreements | Out-Host
    $Jdk = Find-Jdk
    if (-not $Jdk) { throw 'JDK не знайдено після встановлення. Перезапустіть PowerShell і запустіть скрипт ще раз.' }
}
$env:JAVA_HOME = $Jdk
$env:Path = "$Jdk\bin;$env:Path"
[Environment]::SetEnvironmentVariable('JAVA_HOME', $Jdk, 'User')
Info "JAVA_HOME = $Jdk"

# ---------- 2. Android Studio (необов'язково) ----------
Step '2/6  Android Studio'
if ($NoStudio) { Info 'Пропущено (-NoStudio).' }
elseif ((Test-Path 'C:\Program Files\Android\Android Studio\bin\studio64.exe') -or (Test-Path 'C:\AndroidStudio\bin\studio64.exe')) { Info 'Вже встановлено.' }
else {
    Info 'Встановлюю Android Studio через winget (~1 ГБ)...'
    winget install -e --id Google.AndroidStudio --silent --accept-package-agreements --accept-source-agreements | Out-Host
}

# ---------- 3. Android SDK command-line tools ----------
Step '3/6  Android SDK'
$Sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
New-Item -ItemType Directory -Force $Sdk | Out-Null
$SdkManager = "$Sdk\cmdline-tools\latest\bin\sdkmanager.bat"
if (-not (Test-Path $SdkManager)) {
    Info 'Завантажую command-line tools з dl.google.com...'
    $xml = (Invoke-WebRequest 'https://dl.google.com/android/repository/repository2-3.xml' -UseBasicParsing).Content
    $zipName = ([regex]::Matches($xml, 'commandlinetools-win-\d+_latest\.zip') | Select-Object -Last 1).Value
    if (-not $zipName) { $zipName = 'commandlinetools-win-13114758_latest.zip' }
    $zip = "$env:TEMP\$zipName"
    Invoke-WebRequest "https://dl.google.com/android/repository/$zipName" -OutFile $zip -UseBasicParsing
    $tmp = "$env:TEMP\cmdline-tools-unpack"
    if (Test-Path $tmp) { Remove-Item $tmp -Recurse -Force }
    Expand-Archive $zip $tmp
    New-Item -ItemType Directory -Force "$Sdk\cmdline-tools" | Out-Null
    if (Test-Path "$Sdk\cmdline-tools\latest") { Remove-Item "$Sdk\cmdline-tools\latest" -Recurse -Force }
    Move-Item "$tmp\cmdline-tools" "$Sdk\cmdline-tools\latest"
    Remove-Item $zip, $tmp -Recurse -Force -ErrorAction SilentlyContinue
}
$env:ANDROID_HOME = $Sdk
[Environment]::SetEnvironmentVariable('ANDROID_HOME', $Sdk, 'User')
Info "ANDROID_HOME = $Sdk"

$abi = if ($env:PROCESSOR_ARCHITECTURE -eq 'ARM64') { 'arm64-v8a' } else { 'x86_64' }
$image = "system-images;android-35;google_apis;$abi"
$pkgs = @('platform-tools', 'platforms;android-36', 'build-tools;36.0.0')
if (-not $NoEmulator) { $pkgs += @('emulator', $image) }

Info 'Приймаю ліцензії SDK...'
$yes = ('y' + [Environment]::NewLine) * 50
$yes | & $SdkManager --licenses --sdk_root="$Sdk" | Out-Null
Info "Встановлюю пакети: $($pkgs -join ', ')  (кілька ГБ, зачекайте)..."
& $SdkManager --sdk_root="$Sdk" @pkgs | Where-Object { $_ -notmatch '^\[=*' } | Out-Host

# ---------- 4. Емулятор (AVD) ----------
Step '4/6  Емулятор'
$Avd = 'Bdzilnik_Pixel'
if ($NoEmulator) { Info 'Пропущено (-NoEmulator).' }
else {
    $AvdManager = "$Sdk\cmdline-tools\latest\bin\avdmanager.bat"
    $exists = (& $AvdManager list avd 2>$null) -match "Name: $Avd"
    if ($exists) { Info "AVD $Avd вже існує." }
    else {
        'no' | & $AvdManager create avd -n $Avd -k $image -d pixel_6 --force | Out-Null
        Info "Створено AVD $Avd (Pixel 6, Android 15)."
    }
    # Апаратне прискорення (Windows Hypervisor Platform) — без нього емулятор дуже повільний
    $hv = Get-WindowsOptionalFeature -Online -FeatureName HypervisorPlatform -ErrorAction SilentlyContinue
    if ($hv -and $hv.State -ne 'Enabled') {
        Write-Host '  Увага: не ввімкнено "Платформа гіпервізора Windows" — емулятор працюватиме повільно.' -ForegroundColor Yellow
        Write-Host '  Увімкнути (потрібні права адміністратора і перезавантаження):' -ForegroundColor Yellow
        Write-Host '    Enable-WindowsOptionalFeature -Online -FeatureName HypervisorPlatform -All' -ForegroundColor Yellow
    }
}

# ---------- 5. local.properties ----------
Step '5/6  local.properties'
$lp = Join-Path $Root 'local.properties'
if (-not (Test-Path $lp)) {
    "sdk.dir=$($Sdk -replace '\\', '/')`r`n# NP_API_KEY=  (необов'язково — API Нової Пошти працює й без ключа)" | Set-Content $lp -Encoding ASCII
    Info 'Створено local.properties.'
} else { Info 'Вже існує — не чіпаю.' }

# ---------- 6. Збірка ----------
Step '6/6  Збірка APK (перший раз ~5-10 хв: Gradle завантажує залежності)'
Push-Location $Root
try {
    & .\gradlew.bat assembleDebug --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'Збірка не вдалася — дивіться повідомлення вище.' }
} finally { Pop-Location }
$Apk = Join-Path $Root 'app\build\outputs\apk\debug\app-debug.apk'
Info "Готово: $Apk"

if ($Run -and -not $NoEmulator) {
    Step 'Запуск емулятора і встановлення застосунку'
    $adb = "$Sdk\platform-tools\adb.exe"
    Start-Process "$Sdk\emulator\emulator.exe" -ArgumentList "-avd $Avd"
    Info 'Чекаю завантаження емулятора...'
    & $adb wait-for-device
    do { Start-Sleep 3; $boot = (& $adb shell getprop sys.boot_completed 2>$null) } until ($boot -match '1')
    & $adb install -r $Apk | Out-Host
    & $adb shell am start -n com.bdzilnik.crm/.MainActivity | Out-Host
}

Write-Host "`nВсе встановлено." -ForegroundColor Green
Write-Host '  Відкрити в Android Studio: File > Open > папка проєкту, потім кнопка Run.'
Write-Host '  Або з консолі:  .\setup.ps1 -Run   (емулятор + встановлення APK)'
