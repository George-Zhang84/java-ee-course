# stop-all.ps1 - stop the B9 deployment
#
# Usage:
#   powershell -ExecutionPolicy Bypass -File deploy\stop-all.ps1
#   powershell -ExecutionPolicy Bypass -File deploy\stop-all.ps1 -RemoveVolumes
#   powershell -ExecutionPolicy Bypass -File deploy\stop-all.ps1 -RemoveVolumes -RemoveImages
#
# Default behaviour keeps the mysql-data / redis-data volumes, so the next
# start-all.ps1 skips SQL initialisation and keeps existing orders/users.
# Use -RemoveVolumes to wipe the databases (init-db runs all 11 SQL scripts again).
#
# NOTE: keep this file ASCII-only and save it as UTF-8 *with BOM*.

[CmdletBinding()]
param(
    [switch]$RemoveVolumes,
    [switch]$RemoveImages
)

$ErrorActionPreference = 'Stop'

$deployDir = $PSScriptRoot
$composeFile = Join-Path $deployDir 'docker-compose.yml'

$arguments = @('compose', '-f', $composeFile, 'down')
if ($RemoveVolumes) { $arguments += '--volumes' }
if ($RemoveImages) { $arguments += '--rmi'; $arguments += 'local' }

Write-Host ''
Write-Host ("=== docker {0} ===" -f ($arguments -join ' ')) -ForegroundColor Cyan

& docker @arguments
if ($LASTEXITCODE -ne 0) {
    throw ("docker compose down failed (exit code {0})" -f $LASTEXITCODE)
}

Write-Host ''
if ($RemoveVolumes) {
    Write-Host 'stopped, data volumes removed (next start re-runs the 11 SQL scripts)' -ForegroundColor Yellow
}
else {
    Write-Host 'stopped, data volumes kept (mysql-data / redis-data)' -ForegroundColor Green
}

Write-Host ''
Write-Host 'remaining containers:'
& docker ps --filter 'name=trade-' --format '  {{.Names}}  {{.Status}}'
