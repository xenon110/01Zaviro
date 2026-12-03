param(
    [switch]$Clean,
    [switch]$Logs
)

$ErrorActionPreference = "Stop"

$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
if (-not (Test-Path $adb)) {
    throw "adb.exe not found at $adb"
}

$gradle = if (Test-Path ".\gradlew.bat") {
    ".\gradlew.bat"
} else {
    Get-ChildItem -Recurse "$env:USERPROFILE\.gradle\wrapper\dists\gradle-8.9-bin" -Filter "gradle.bat" |
        Select-Object -First 1 -ExpandProperty FullName
}
if (-not $gradle) {
    throw "Gradle executable not found."
}

Write-Host "==> Checking connected Android emulator..." -ForegroundColor Cyan
$devices = (& $adb devices) | Select-String "\tdevice$"
if (-not $devices) {
    $emulatorExe = "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe"
    if (-not (Test-Path $emulatorExe)) {
        throw "No running emulator found and emulator.exe not found at $emulatorExe"
    }
    $avds = (& $emulatorExe -list-avds) | Where-Object { $_.Trim() -ne "" }
    if (-not $avds) {
        throw "No Android Virtual Devices (AVDs) found. Create one in Android Studio Device Manager."
    }
    $avd = ($avds | Select-Object -First 1).Trim()
    Write-Host "==> Starting emulator '$avd'..." -ForegroundColor Yellow
    Start-Process -FilePath $emulatorExe -ArgumentList "-avd", $avd
    & $adb wait-for-device | Out-Null
    Write-Host "==> Waiting for Android to finish booting..." -ForegroundColor Cyan
    while ((& $adb shell getprop sys.boot_completed 2>$null).Trim() -ne "1") {
        Start-Sleep -Seconds 2
    }
    $devices = (& $adb devices) | Select-String "\tdevice$"
}
$serials = $devices | ForEach-Object { ($_ -split "\s+")[0] }
$usbSerial = $serials | Where-Object { $_ -notlike "emulator-*" } | Select-Object -First 1
$targetSerial = if ($usbSerial) { $usbSerial } else { $serials | Select-Object -First 1 }
Write-Host "Using device: $targetSerial" -ForegroundColor Green

if ($Clean) {
    Write-Host "==> Uninstalling previous com.pulse.app.debug..." -ForegroundColor Yellow
    & $adb -s $targetSerial uninstall com.pulse.app.debug | Out-Null
}

Write-Host "==> Building debug APK..." -ForegroundColor Cyan
& $gradle :app:assembleDebug --no-daemon
if ($LASTEXITCODE -ne 0) {
    throw "Gradle assembleDebug failed with exit code $LASTEXITCODE"
}

$apk = "app\build\outputs\apk\debug\app-debug.apk"
if (-not (Test-Path $apk)) {
    throw "Debug APK not found at $apk"
}

Write-Host "==> Installing debug APK via adb..." -ForegroundColor Cyan
& $adb -s $targetSerial install -r $apk
if ($LASTEXITCODE -ne 0) {
    throw "adb install failed with exit code $LASTEXITCODE"
}

Write-Host "==> Launching Pulse (com.pulse.app.debug/com.pulse.app.ui.MainActivity)..." -ForegroundColor Cyan
& $adb -s $targetSerial shell am start -W -n com.pulse.app.debug/com.pulse.app.ui.MainActivity
if ($LASTEXITCODE -ne 0) {
    throw "Failed to launch MainActivity."
}

Start-Sleep -Seconds 2
$appPid = (& $adb -s $targetSerial shell pidof com.pulse.app.debug).Trim()
if ($appPid) {
    Write-Host "==> Verified running! PID: $appPid" -ForegroundColor Green
} else {
    Write-Host "==> Warning: app process not found after launch; checking crash logs..." -ForegroundColor Red
    & $adb -s $targetSerial logcat -d -t 40 *:E
    exit 1
}

if ($Logs) {
    Write-Host "==> Streaming Pulse logs (Ctrl+C to stop)..." -ForegroundColor Cyan
    & $adb -s $targetSerial logcat --pid=$appPid
}
