param(
    [string]$OutputDir = "..\..\outputs",
    [ValidateSet("Tencent", "Official", "Custom")]
    [string]$SdkSource = "Tencent",
    [string]$MirrorBase = "https://mirrors.cloud.tencent.com/AndroidSDK",
    [string]$PlatformZipUrl = "",
    [string]$BuildToolsZipUrl = "",
    [string]$JdkBin = ""
)

$ErrorActionPreference = "Stop"

$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$SdkRoot = Join-Path $ProjectRoot ".android-sdk"
$BuildDir = Join-Path $ProjectRoot "manual-build"
$AppDir = Join-Path $ProjectRoot "app\src\main"
$PackageName = "com.codex.rocoworldtools"
$ApiLevel = "35"
$BuildToolsVersion = "35.0.0"

function Ensure-Directory([string]$Path) {
    New-Item -ItemType Directory -Force -Path $Path | Out-Null
}

function Resolve-Tool([string]$Name) {
    if ($JdkBin) {
        $candidate = Join-Path $JdkBin "$Name.exe"
        if (Test-Path $candidate) { return $candidate }
        $candidateBat = Join-Path $JdkBin "$Name.bat"
        if (Test-Path $candidateBat) { return $candidateBat }
    }

    $cmd = Get-Command $Name -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }

    throw "Required JDK tool not found: $Name. Install JDK 17+ or pass -JdkBin C:\path\to\jdk\bin"
}

function Run-Tool([string]$Exe, [object[]]$Arguments) {
    & $Exe @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw "Command failed ($LASTEXITCODE): $Exe $($Arguments -join ' ')"
    }
}

function Download-If-Missing([string]$Url, [string]$Destination) {
    if (Test-Path $Destination) {
        $item = Get-Item $Destination
        if ($item.Length -gt 0) { return }
    }
    Write-Output "Downloading $Url"
    Invoke-WebRequest -Uri $Url -OutFile $Destination
}

function Install-ZipByMarker([string]$ZipPath, [string]$TargetDir, [string]$MarkerFile) {
    if (Test-Path (Join-Path $TargetDir $MarkerFile)) { return }

    $extractDir = Join-Path $BuildDir ("extract-" + [IO.Path]::GetFileNameWithoutExtension($ZipPath))
    if (Test-Path $extractDir) { Remove-Item -Recurse -Force $extractDir }
    Expand-Archive -Path $ZipPath -DestinationPath $extractDir -Force

    $marker = Get-ChildItem -Path $extractDir -Recurse -Filter $MarkerFile | Select-Object -First 1
    if (-not $marker) {
        throw "Could not find $MarkerFile inside $ZipPath"
    }

    $sourceDir = $marker.Directory.FullName
    Ensure-Directory (Split-Path -Parent $TargetDir)
    if (Test-Path $TargetDir) { Remove-Item -Recurse -Force $TargetDir }
    Move-Item -Path $sourceDir -Destination $TargetDir
}

Ensure-Directory $SdkRoot
Ensure-Directory $BuildDir

if ($SdkSource -eq "Tencent") {
    if (-not $PlatformZipUrl) { $PlatformZipUrl = "$MirrorBase/platform-35_r02.zip" }
    if (-not $BuildToolsZipUrl) { $BuildToolsZipUrl = "$MirrorBase/build-tools_r35_windows.zip" }
} elseif ($SdkSource -eq "Official") {
    if (-not $PlatformZipUrl) { $PlatformZipUrl = "https://dl.google.com/android/repository/platform-35_r02.zip" }
    if (-not $BuildToolsZipUrl) { $BuildToolsZipUrl = "https://dl.google.com/android/repository/build-tools_r35_windows.zip" }
} else {
    if (-not $PlatformZipUrl -or -not $BuildToolsZipUrl) {
        throw "Custom source requires -PlatformZipUrl and -BuildToolsZipUrl"
    }
}

$PlatformZip = Join-Path $BuildDir "platform-35_r02.zip"
$BuildToolsZip = Join-Path $BuildDir "build-tools_r35_windows.zip"
$PlatformDir = Join-Path $SdkRoot "platforms\android-$ApiLevel"
$BuildToolsDir = Join-Path $SdkRoot "build-tools\$BuildToolsVersion"

Download-If-Missing $PlatformZipUrl $PlatformZip
Download-If-Missing $BuildToolsZipUrl $BuildToolsZip
Install-ZipByMarker $PlatformZip $PlatformDir "android.jar"
Install-ZipByMarker $BuildToolsZip $BuildToolsDir "aapt2.exe"

$AndroidJar = Join-Path $PlatformDir "android.jar"
$Aapt2 = Join-Path $BuildToolsDir "aapt2.exe"
$D8 = Join-Path $BuildToolsDir "d8.bat"
$ZipAlign = Join-Path $BuildToolsDir "zipalign.exe"
$ApkSigner = Join-Path $BuildToolsDir "apksigner.bat"

if (-not (Test-Path $AndroidJar)) { throw "Missing android.jar: $AndroidJar" }
if (-not (Test-Path $Aapt2)) { throw "Missing aapt2: $Aapt2" }
if (-not (Test-Path $D8)) { throw "Missing d8: $D8" }
if (-not (Test-Path $ZipAlign)) { throw "Missing zipalign: $ZipAlign" }
if (-not (Test-Path $ApkSigner)) { throw "Missing apksigner: $ApkSigner" }

$Javac = Resolve-Tool "javac"
$Jar = Resolve-Tool "jar"
$Keytool = Resolve-Tool "keytool"

if ($JdkBin) {
    $env:JAVA_HOME = Split-Path -Parent $JdkBin
    $env:PATH = "$JdkBin;$env:PATH"
}

$CompiledRes = Join-Path $BuildDir "compiled-res.zip"
$GeneratedDir = Join-Path $BuildDir "generated"
$ClassesDir = Join-Path $BuildDir "classes"
$DexDir = Join-Path $BuildDir "dex"
$ClassesJar = Join-Path $BuildDir "classes.jar"
$UnsignedApk = Join-Path $BuildDir "unsigned.apk"
$AlignedApk = Join-Path $BuildDir "aligned.apk"
$Keystore = Join-Path $BuildDir "debug.keystore"
$CompileAndroidJar = Join-Path $BuildDir "android-compile.jar"
$ResolvedOutputDir = Resolve-Path (Join-Path $ProjectRoot $OutputDir)
$FinalApk = Join-Path $ResolvedOutputDir "roco-world-tools-v1.apk"

Ensure-Directory $ResolvedOutputDir

foreach ($file in @($CompiledRes, $ClassesJar, $UnsignedApk, $AlignedApk, $FinalApk)) {
    if (Test-Path $file) { Remove-Item -Force $file }
}
foreach ($dir in @($GeneratedDir, $ClassesDir, $DexDir)) {
    if (Test-Path $dir) { Remove-Item -Recurse -Force $dir }
    Ensure-Directory $dir
}

Copy-Item -Path $AndroidJar -Destination $CompileAndroidJar -Force

Run-Tool $Aapt2 @("compile", "--dir", (Join-Path $AppDir "res"), "-o", $CompiledRes)
Run-Tool $Aapt2 @(
    "link",
    "-o", $UnsignedApk,
    "-I", $AndroidJar,
    "--manifest", (Join-Path $AppDir "AndroidManifest.xml"),
    "-R", $CompiledRes,
    "-A", (Join-Path $AppDir "assets"),
    "--java", $GeneratedDir,
    "--auto-add-overlay",
    "--min-sdk-version", "23",
    "--target-sdk-version", $ApiLevel,
    "--version-code", "5",
    "--version-name", "1.4"
)

$JavaFiles = @()
$JavaFiles += Get-ChildItem -Path $GeneratedDir -Recurse -Filter *.java | ForEach-Object { $_.FullName }
$JavaFiles += Get-ChildItem -Path (Join-Path $AppDir "java") -Recurse -Filter *.java | ForEach-Object { $_.FullName }

$JavacArgs = @("-encoding", "UTF-8", "-source", "8", "-target", "8", "-classpath", $CompileAndroidJar, "-d", $ClassesDir) + $JavaFiles
Run-Tool $Javac $JavacArgs
Run-Tool $Jar @("cf", $ClassesJar, "-C", $ClassesDir, ".")
Run-Tool $D8 @("--lib", $AndroidJar, "--output", $DexDir, $ClassesJar)
Run-Tool $Jar @("uf", $UnsignedApk, "-C", $DexDir, "classes.dex")
Run-Tool $ZipAlign @("-f", "-p", "4", $UnsignedApk, $AlignedApk)

if (-not (Test-Path $Keystore)) {
    Run-Tool $Keytool @(
        "-genkeypair",
        "-keystore", $Keystore,
        "-storepass", "android",
        "-keypass", "android",
        "-alias", "roco-tools",
        "-keyalg", "RSA",
        "-keysize", "2048",
        "-validity", "10000",
        "-dname", "CN=Roco World Tools,O=Codex,C=CN"
    )
}

Run-Tool $ApkSigner @(
    "sign",
    "--ks", $Keystore,
    "--ks-pass", "pass:android",
    "--key-pass", "pass:android",
    "--out", $FinalApk,
    $AlignedApk
)

Run-Tool $ApkSigner @("verify", "--verbose", $FinalApk)
Write-Output "APK written to $FinalApk"
