# Windows wrapper for tools/camp_acceptance.py.
#
# The real runner is Python so the same command works on the Linux CI image; this file
# exists because earlier notes referred to a PowerShell entry point. It forwards the
# exit code, so a failed sequence fails the caller too.

$ErrorActionPreference = 'Stop'
$python = Get-Command python -ErrorAction SilentlyContinue
if (-not $python) {
    Write-Error 'python is required to run the camp acceptance'
    exit 2
}
& python (Join-Path $PSScriptRoot 'camp_acceptance.py') @args
exit $LASTEXITCODE
