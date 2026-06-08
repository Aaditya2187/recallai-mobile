# Verifies debug APK and copies a phone-friendly name to Desktop + Documents.
$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path $PSScriptRoot -Parent
$Apk = Join-Path $ProjectRoot "app\build\outputs\apk\debug\app-debug.apk"
$JavaHome = "C:\Program Files\Android\Android Studio\jbr"
$Bt = "$env:LOCALAPPDATA\Android\Sdk\build-tools\37.0.0"
$LogPath = Join-Path $ProjectRoot "debug-1ff7a3.log"

function Write-DebugLog($hypothesisId, $message, $data) {
    $entry = @{
        sessionId = "1ff7a3"
        hypothesisId = $hypothesisId
        location = "verify-and-package-apk.ps1"
        message = $message
        data = $data
        timestamp = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
        runId = "apk-verify"
    } | ConvertTo-Json -Compress
    Add-Content -Path $LogPath -Value $entry
}

if (-not (Test-Path $Apk)) {
    Write-DebugLog "H2" "apk_missing" @{ path = $Apk }
    Write-Error "APK not found. Run: gradlew :app:assembleDebug"
}

$f = Get-Item $Apk
$hash = (Get-FileHash $Apk -Algorithm SHA256).Hash
$env:JAVA_HOME = $JavaHome
$signOut = & "$Bt\apksigner.bat" verify --verbose $Apk 2>&1 | Out-String
$badging = & "$Bt\aapt.exe" dump badging $Apk 2>&1 | Select-String "package:|sdkVersion|targetSdk|native-code|application-debuggable" | ForEach-Object { $_.Line }

Write-DebugLog "H1" "apk_stats" @{
    sizeBytes = $f.Length
    sizeMb = [math]::Round($f.Length / 1MB, 2)
    sha256 = $hash
    modified = $f.LastWriteTime.ToString("o")
}
Write-DebugLog "H3" "apk_signing" @{ verifyOutput = $signOut.Trim() }
Write-DebugLog "H4" "apk_badging" @{ lines = $badging }

$destName = "RecallAI-install.apk"
$desktop = [Environment]::GetFolderPath("Desktop")
$docs = [Environment]::GetFolderPath("MyDocuments")
foreach ($dir in @($desktop, $docs, $ProjectRoot)) {
    Copy-Item $Apk (Join-Path $dir $destName) -Force
}

$readme = @"
RecallAI install package
========================
File: RecallAI-install.apk
Size: $($f.Length) bytes ($([math]::Round($f.Length/1MB, 2)) MB)
SHA256: $hash

On phone (Samsung S24 FE):
1. Copy RecallAI-install.apk to phone Downloads (Quick Share / USB / Drive FULL download)
2. My Files -> Downloads -> RecallAI-install.apk -> Install
3. After install, Settings -> Apps -> search RecallAI

Verify download integrity on phone: file size must be $($f.Length) bytes.

If install still fails, use Wireless debugging +:
  adb install -r RecallAI-install.apk

APK diagnostics:
$($badging -join "`n")

Signing:
$($signOut.Trim())
"@
$readme | Set-Content (Join-Path $desktop "RecallAI-INSTALL-README.txt") -Encoding UTF8
$readme | Set-Content (Join-Path $ProjectRoot "RecallAI-INSTALL-README.txt") -Encoding UTF8

Write-Host "OK: $destName copied to Desktop, Documents, and project root."
Write-Host "SHA256: $hash"
Write-Host "Size: $($f.Length) bytes"
