param(
    [ValidateSet('tv', 'celular')]
    [string]$Target = 'tv'
)

$projectRoot = Split-Path -Parent $PSScriptRoot
$sharedTools = Join-Path $env:USERPROFILE 'Documents\Codex\tools'
$androidSetup = Join-Path $sharedTools 'enable-android.ps1'
if (-not (Test-Path -LiteralPath $androidSetup)) {
    throw "Não encontrei as ferramentas Android compartilhadas em $sharedTools"
}
. $androidSetup

$flavor = if ($Target -eq 'tv') { 'Tv' } else { 'Phone' }
$localBuild = Join-Path $env:TEMP 'Formigueiro-LDZ\app-build'
$arguments = @('--offline', '--no-daemon', "-PformigueiroBuildDir=$localBuild")
$aapt2 = Join-Path $env:ANDROID_HOME 'build-tools\34.0.0\aapt2.exe'
if (Test-Path -LiteralPath $aapt2) {
    $arguments += "-Pandroid.aapt2FromMavenOverride=$($aapt2 -replace '\\', '/')"
}
$arguments += ":app:assemble${flavor}Debug"

Push-Location $projectRoot
try {
    & gradle @arguments
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    $apkName = if ($Target -eq 'tv') { 'app-tv-debug.apk' } else { 'app-phone-debug.apk' }
    $outputFlavor = if ($Target -eq 'tv') { 'tv' } else { 'phone' }
    $apkSource = Join-Path $localBuild "outputs\apk\$outputFlavor\debug\$apkName"
    $distribution = Join-Path $projectRoot 'dist'
    New-Item -ItemType Directory -Force -Path $distribution | Out-Null
    $artifactName = if ($Target -eq 'tv') { 'Formigueiro-LDZ-android-tv.apk' } else { 'Formigueiro-LDZ-celular.apk' }
    $apkTarget = Join-Path $distribution $artifactName
    Copy-Item -LiteralPath $apkSource -Destination $apkTarget -Force
    Write-Output "APK gerado: $apkTarget"
} finally {
    Pop-Location
}
