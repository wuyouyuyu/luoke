param(
    [string]$AdbPath = "adb",
    [string]$OutputPath = "..\..\outputs\roco-runtime-log.txt"
)

$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$resolvedOutput = Join-Path $projectRoot $OutputPath
$outputDirectory = Split-Path -Parent $resolvedOutput
New-Item -ItemType Directory -Force -Path $outputDirectory | Out-Null

& $AdbPath get-state | Out-Null
if ($LASTEXITCODE -ne 0) {
    throw "No authorized Android device found. Enable USB debugging, connect the phone, and approve the prompt on the device."
}

Write-Output "Listening for Roco World Tools errors. Press Ctrl+C to stop."
& $AdbPath logcat -v time "RocoWorldTools:E" "AndroidRuntime:E" "*:S" |
    Tee-Object -FilePath $resolvedOutput -Append
