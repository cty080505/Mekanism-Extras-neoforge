# Fast compile of the mod, bypassing Gradle.
#
# Gradle spends about two and a half minutes before it even starts compiling here, most of it
# in the configuration phase. A direct javac call with the same classpath takes about ten
# seconds.
#
# Usage: tools\compile-fast.ps1
# Run tools\bootstrap.ps1 once first.

$ErrorActionPreference = 'Continue'   # javac writes notes to stderr; those must not abort the script
$tools = $PSScriptRoot
$repo = Split-Path $tools -Parent

$j = Get-Content "$tools\runserver.json" -Raw | ConvertFrom-Json
$javac = "$($j.env.JAVA_HOME)\bin\javac.exe"

# The dumped classpath is the runtime classpath, so compileOnly dependencies are missing:
#   - lombok  (compileOnly in build.gradle, jar not in the local gradle cache)
#   - emi api (compileOnly in build.gradle, installed in the local maven repository)
$extra = @()

$stub = "$tools\lombok-stub\lombok-stub.jar"
if (-not (Test-Path $stub)) { Write-Output "  lombok stub jar missing: $stub"; Write-Output '  run tools\bootstrap.ps1 first'; exit 1 }
$extra += $stub

$emi = @(Get-ChildItem "$env:USERPROFILE\.m2\repository\dev\emi" -Recurse -File -Filter '*-api.jar' -ErrorAction SilentlyContinue)
if ($emi.Count -eq 0) { Write-Output '  emi api jar not found in the local maven repository'; exit 1 }
$extra += $emi[0].FullName

$cp = (@($j.cp) + $extra) -join ';'

$srcRoot = "$repo\src\main\java"
$outDir = "$repo\build\classes\java\main"
$srcList = "$tools\sources.txt"

# no BOM: javac reads the arg file literally, so a BOM would become part of the first filename
$paths = @(Get-ChildItem $srcRoot -Recurse -File -Filter '*.java' | ForEach-Object { $_.FullName })
[System.IO.File]::WriteAllLines($srcList, $paths, (New-Object System.Text.UTF8Encoding($false)))

$t0 = Get-Date
$javacLog = "$tools\javac.log"
& $javac -encoding UTF-8 -nowarn --release 21 `
    -cp $cp -d $outDir "@$srcList" 2>&1 | Out-File $javacLog -Encoding UTF8
$rc = $LASTEXITCODE
$t1 = Get-Date

if ($rc -ne 0) {
    Write-Output ("  javac failed (" + [int]($t1 - $t0).TotalSeconds + "s)")
    Get-Content $javacLog -Encoding UTF8 | Where-Object { $_ -match '\.java:\d+' } | Select-Object -First 12 |
        ForEach-Object { Write-Output ("   " + $_) }
    exit $rc
}

# resources are copied, not compiled; lang files change often and javac does not touch them
$resSrc = "$repo\src\main\resources"
$resOut = "$repo\build\resources\main"
if (Test-Path $resSrc) {
    Copy-Item "$resSrc\*" $resOut -Recurse -Force -ErrorAction SilentlyContinue
}
$t2 = Get-Date

Write-Output ("  javac : {0:N0}s" -f ($t1 - $t0).TotalSeconds)
Write-Output ("  res   : {0:N0}s" -f ($t2 - $t1).TotalSeconds)
Write-Output ("  total : {0:N0}s" -f ($t2 - $t0).TotalSeconds)
