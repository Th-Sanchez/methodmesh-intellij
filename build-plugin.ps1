$ErrorActionPreference = "Stop"

$PluginDir = $PSScriptRoot
$PropsFile = Join-Path $PluginDir "gradle.properties"
$IdePath = ""
if (Test-Path $PropsFile) {
    $line = Get-Content $PropsFile | Where-Object { $_ -match "^localIdePath\s*=" } | Select-Object -First 1
    if ($line) {
        $IdePath = ($line -split "=", 2)[1].Trim()
    }
}

$JbrPath = if ($IdePath) { Join-Path $IdePath "jbr" } else { "" }
if ($JbrPath -and (Test-Path (Join-Path $JbrPath "bin\javac.exe"))) {
    $env:JAVA_HOME = $JbrPath
    Write-Host "Using IntelliJ JBR JDK: $JbrPath" -ForegroundColor Cyan
}

Push-Location $PluginDir
try {
    & .\gradlew.bat buildPlugin
    if ($LASTEXITCODE -ne 0) {
        throw "gradlew buildPlugin failed with exit code $LASTEXITCODE"
    }
} finally {
    Pop-Location
}
