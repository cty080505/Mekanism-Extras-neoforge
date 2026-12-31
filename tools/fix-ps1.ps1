# Adds a UTF-8 BOM to PowerShell 5.1 scripts and checks their syntax.
# Windows PowerShell 5.1 reads .ps1 files as ANSI when there is no BOM, so any
# non ascii comment breaks the parser. Run this after every edit of a .ps1 file.
param([string[]]$Path)

foreach ($f in $Path) {
    if (-not (Test-Path -LiteralPath $f)) { Write-Output "  missing: $f"; continue }
    $c = [System.IO.File]::ReadAllText($f, [System.Text.Encoding]::UTF8)
    [System.IO.File]::WriteAllText($f, $c, (New-Object System.Text.UTF8Encoding($true)))
    $errs = $null
    $null = [System.Management.Automation.Language.Parser]::ParseFile($f, [ref]$null, [ref]$errs)
    if ($errs -and $errs.Count -gt 0) {
        Write-Output ("  " + [System.IO.Path]::GetFileName($f) + " SYNTAX ERRORS: " + $errs.Count)
        $errs | Select-Object -First 3 | ForEach-Object { Write-Output ("     L" + $_.Extent.StartLineNumber + ": " + $_.Message) }
    } else {
        Write-Output ("  " + [System.IO.Path]::GetFileName($f) + " BOM added, syntax OK")
    }
}
