# Starts the NeoForge dev server directly, bypassing Gradle.
#
# Gradle needs about two and a half minutes before the server is even started, almost all of it
# in the configuration phase. Starting the same server straight from java takes about twenty
# seconds.
#
# Usage: tools\run-server-fast.ps1 <test script name> [timeout seconds]
# The test script is looked up in runs/server/kubejs/server_scripts and is expected to print
# [TASK_DONE] when it is finished.
#
# Run tools\bootstrap.ps1 once first.

param(
    [Parameter(Mandatory = $true)][string]$ScriptName,
    [int]$TimeoutSeconds = 300
)

$ErrorActionPreference = 'Continue'
$tools = $PSScriptRoot
$repo = Split-Path $tools -Parent

$log = "$tools\$($ScriptName -replace '\.js$','').fast.log"
$errLog = "$tools\$($ScriptName -replace '\.js$','').fast.err.log"

$j = Get-Content "$tools\runserver.json" -Raw | ConvertFrom-Json

Remove-Item $log, $errLog -Force -ErrorAction SilentlyContinue
Get-Process java, javaw -ErrorAction SilentlyContinue |
    ForEach-Object { Stop-Process -Id $_.Id -Force -ErrorAction SilentlyContinue }
Start-Sleep -Seconds 1

# environment variables have to be set in this process, the child inherits them
foreach ($p in $j.env.PSObject.Properties) {
    if ($p.Name -and $p.Name -notmatch '=') {
        Set-Item -Path ("Env:" + $p.Name) -Value ([string]$p.Value) -ErrorAction SilentlyContinue
    }
}

# Windows PowerShell 5.1 runs on .NET Framework and has no ProcessStartInfo.ArgumentList,
# so the command line is assembled by hand. It is about 21k characters, under the 32767 limit.
# systemProperties matter: ignoreList tells bootstraplauncher which jars must not be treated as
# modules, and legacyClassPath.file points at the real Minecraft classpath.
$parts = @('-p', ('"' + [string]$j.jvmArgs[1] + '"'))
for ($i = 2; $i -lt $j.jvmArgs.Count; $i++) { $parts += [string]$j.jvmArgs[$i] }
if ($j.sysProps) {
    foreach ($p in $j.sysProps.PSObject.Properties) {
        if ($null -ne $p.Value) { $parts += ('-D' + $p.Name + '="' + [string]$p.Value + '"') }
    }
}
$parts += '-cp'
$parts += ('"' + ($j.cp -join ';') + '"')
$parts += [string]$j.main
foreach ($a in $j.args) { $parts += [string]$a }

$t0 = Get-Date
$proc = Start-Process -FilePath "$($j.env.JAVA_HOME)\bin\java.exe" -ArgumentList ($parts -join ' ') `
    -WorkingDirectory ([string]$j.working) -NoNewWindow -PassThru `
    -RedirectStandardOutput $log -RedirectStandardError $errLog

$deadline = $t0.AddSeconds($TimeoutSeconds)
$ok = $false
while ((Get-Date) -lt $deadline) {
    Start-Sleep -Milliseconds 1000
    if ($proc.HasExited) { break }
    $c = Get-Content $log -Raw -ErrorAction SilentlyContinue
    if ($c -and $c -match '\[TASK_DONE\]') { $ok = $true; break }
}
$t1 = Get-Date

if (-not $proc.HasExited) {
    # The server calls stop() itself, but it keeps the process alive while it saves the world.
    # Give it a moment to flush the log, then kill it instead of waiting for a clean exit.
    if (-not $proc.WaitForExit(5000)) { $proc.Kill() }
}
$t2 = Get-Date

Write-Output ("  caught: " + $ok)
Write-Output ("  start to result : {0:N0}s" -f ($t1 - $t0).TotalSeconds)
Write-Output ("  shutdown        : {0:N0}s" -f ($t2 - $t1).TotalSeconds)
Write-Output ("  total           : {0:N0}s" -f ($t2 - $t0).TotalSeconds)

foreach ($f in @($log, $errLog)) {
    if (-not (Test-Path $f)) { continue }
    $lines = Get-Content $f -Encoding UTF8
    if ($f -eq $log) {
        $lines | Where-Object { $_ -match '\[T\d' } | ForEach-Object {
            Write-Output ("  " + ($_ -replace '.*?(\[(?:T\d[\d.]*)\].*)', '$1').Trim())
        }
    }
    $e = $lines | Where-Object { $_ -match "$([regex]::Escape($ScriptName))#" -and $_ -match 'Error' }
    if ($e) {
        Write-Output "  !! script errors in $([System.IO.Path]::GetFileName($f))"
        $e | Select-Object -First 2 | ForEach-Object { Write-Output ("     " + $_.Trim().Substring(0, [Math]::Min(300, $_.Trim().Length))) }
    }
}
