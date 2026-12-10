# Two-phase camp settlement acceptance, as one repeatable command.
#
# Resets the acceptance run directory, then starts a real dedicated server six times:
#   1  charge landed, authorization failed
#   2  restart + JOIN finishes it
#   3  second login changes nothing, then advances
#   4  charge again and drop the world receipt before the save
#   5  restart rebuilds the receipt from the player save; the pending intent is kept
#   6  restart again: the receipt is complete in the loaded save, so pending is cleared
#
# Every start must print ACCEPTANCE PASS lines and no FAIL. The script fails if any
# start fails, so it is safe to run from CI or by hand.
#
# Why a script instead of a bare Gradle run: the phases share one world and one player
# file, so a dirty directory would rerun phase 1 against existing receipts (PR #34
# review, P2). This resets it first and makes the sequence explicit.

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$run = Join-Path $root 'run\camp-acceptance'
$env:JAVA_HOME = if ($env:JAVA_HOME) { $env:JAVA_HOME } else { 'C:\Users\114514\.jdks\jdk-25.0.5.1+2' }

if (Test-Path $run) {
    foreach ($name in 'world', 'g2-camp-acceptance.phase', 'g2-camp-acceptance.result',
                      'g2-camp-acceptance.idem') {
        $path = Join-Path $run $name
        if (Test-Path $path) { Remove-Item -Recurse -Force $path }
    }
} else {
    New-Item -ItemType Directory -Force -Path $run | Out-Null
}

Set-Content -Path (Join-Path $run 'eula.txt') -Value 'eula=true' -Encoding ascii
$properties = @(
    'online-mode=false', 'level-type=minecraft:flat', 'level-name=world',
    'spawn-protection=0', 'max-players=4', 'view-distance=4', 'simulation-distance=4',
    'difficulty=peaceful', 'allow-nether=false', 'enable-command-block=false',
    'sync-chunk-writes=false'
)
Set-Content -Path (Join-Path $run 'server.properties') -Value $properties -Encoding ascii
Set-Content -Path (Join-Path $run 'g2-camp-acceptance.phase') -Value '1' -Encoding ascii

$failed = $false
for ($i = 1; $i -le 6; $i++) {
    Write-Host "=== camp acceptance start $i ==="
    $output = & (Join-Path $root 'gradlew.bat') runCampAcceptance --console=plain 2>&1 |
        Out-String
    $lines = $output -split "`r?`n" | Where-Object { $_ -match 'ACCEPTANCE (PASS|FAIL|INFO)' }
    $lines | ForEach-Object { Write-Host $_ }
    if ($lines -match 'ACCEPTANCE FAIL' -or $LASTEXITCODE -ne 0) {
        $failed = $true
        Write-Host "start $i FAILED"
        break
    }
}

$result = Join-Path $run 'g2-camp-acceptance.result'
if (Test-Path $result) {
    Write-Host '=== result file ==='
    Get-Content $result | Write-Host
}

if ($failed) { exit 1 }
Write-Host 'camp acceptance: all starts passed'
