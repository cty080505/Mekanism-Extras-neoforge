# One time setup for the fast test scripts.
#
# 1. asks Gradle for the java command line the runServer task uses and writes tools/runserver.json
# 2. builds a small stub jar for lombok.Generated, which is needed because lombok is a
#    compileOnly dependency and its jar is not in the local Gradle cache
#
# Step 1 takes a couple of minutes because it goes through Gradle.

$ErrorActionPreference = 'Continue'
$tools = $PSScriptRoot
$repo = Split-Path $tools -Parent
Set-Location $repo

$env:JAVA_HOME = if ($env:JAVA_HOME) { $env:JAVA_HOME } else { 'D:\working\mc\dragonwell-21.0.5.0.5+9-GA' }
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"

$json = "$tools\runserver.json"
$buildFiles = @("$repo\build.gradle", "$repo\gradle.properties") | Where-Object { Test-Path $_ }
$stale = $true
if (Test-Path $json) {
    $jsonTime = (Get-Item $json).LastWriteTime
    $stale = $false
    foreach ($bf in $buildFiles) {
        if ((Get-Item $bf).LastWriteTime -gt $jsonTime) { $stale = $true }
    }
}

if ($stale) {
    $t0 = Get-Date
    & .\gradlew.bat -I "$tools\print-runserver.gradle" printRunServer --console=plain 2>&1 |
        Select-String -Pattern 'WROTE|BUILD (SUCCESSFUL|FAILED)' | ForEach-Object { Write-Output ("  " + $_.Line.Trim()) }
    Write-Output ("  gradle step: " + [int]((Get-Date) - $t0).TotalSeconds + "s")
} else {
    Write-Output '  runserver.json is up to date, skipping the gradle step'
}

if (-not (Test-Path $json)) { Write-Output '  runserver.json was not written'; exit 1 }

# build the lombok stub
$stubSrc = "$tools\lombok-stub\src\lombok\Generated.java"
$stubClasses = "$tools\lombok-stub\classes"
$stubJar = "$tools\lombok-stub\lombok-stub.jar"
Remove-Item $stubClasses -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $stubClasses | Out-Null
& "$env:JAVA_HOME\bin\javac.exe" -encoding UTF-8 --release 21 -d $stubClasses $stubSrc
if ($LASTEXITCODE -ne 0) { Write-Output '  lombok stub failed to compile'; exit 1 }
Remove-Item $stubJar -Force -ErrorAction SilentlyContinue
Push-Location $stubClasses
& "$env:JAVA_HOME\bin\jar.exe" --create --file $stubJar lombok
Pop-Location
Write-Output ("  lombok stub: " + (Get-Item $stubJar).Length + " bytes")
Write-Output '  ready'
