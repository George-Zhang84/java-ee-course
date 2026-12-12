# start-all.ps1 - B9 one-click deployment for the trade microservice stack
#
# Usage:
#   powershell -ExecutionPolicy Bypass -File deploy\start-all.ps1
#   powershell -ExecutionPolicy Bypass -File deploy\start-all.ps1 -SkipBuild
#   powershell -ExecutionPolicy Bypass -File deploy\start-all.ps1 -TimeoutSeconds 180
#
# What it does:
#   1. checks that docker is reachable and that the 8 jars exist
#   2. docker compose build   (skipped with -SkipBuild)
#   3. docker compose up -d
#   4. polls http://127.0.0.1:<port>/actuator/health for up to 120s
#   5. prints one status row per service
#
# NOTE: keep this file ASCII-only and save it as UTF-8 *with BOM*.
#       Windows PowerShell 5.1 reads BOM-less UTF-8 as GBK and mangles non-ASCII text.

[CmdletBinding()]
param(
    [switch]$SkipBuild,
    [int]$TimeoutSeconds = 120
)

$ErrorActionPreference = 'Stop'

$deployDir = $PSScriptRoot
$rootDir = Split-Path -Parent $deployDir

# service name -> host port (hard-coded: gateway routes and nginx expect these ports)
$services = [ordered]@{
    gateway = 8080
    auth    = 8101
    user    = 8102
    product = 8103
    order   = 8104
    file    = 8105
    wallet  = 8106
    notify  = 8107
}

function Invoke-Compose {
    param([string[]]$Arguments)
    & docker compose @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw ("docker compose {0} failed (exit code {1})" -f ($Arguments -join ' '), $LASTEXITCODE)
    }
}

function Test-HealthEndpoint {
    param([int]$Port)
    try {
        $response = Invoke-WebRequest -Uri ("http://127.0.0.1:{0}/actuator/health" -f $Port) `
            -UseBasicParsing -TimeoutSec 3
        return ($response.StatusCode -eq 200)
    }
    catch {
        return $false
    }
}

Write-Host ''
Write-Host '=== [0/3] preflight ===' -ForegroundColor Cyan

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    throw 'docker CLI not found in PATH. Install Docker Desktop and reopen the shell.'
}
& docker version --format '{{.Server.Version}}' 2>$null | Out-Null
if ($LASTEXITCODE -ne 0) {
    throw 'Docker daemon is not reachable. Start Docker Desktop and retry.'
}

$missing = @()
foreach ($name in $services.Keys) {
    $jar = Join-Path $rootDir ("{0}\target\{0}-1.0.0.jar" -f $name)
    if (-not (Test-Path -LiteralPath $jar)) {
        $missing += $jar
    }
}
if ($missing.Count -gt 0) {
    foreach ($jar in $missing) {
        Write-Host ("  MISSING JAR: {0}" -f $jar) -ForegroundColor Red
    }
    throw 'Build the jars first: mvn -o -DskipTests package'
}
Write-Host '  jars: OK (8/8)' -ForegroundColor Green

Push-Location -LiteralPath $deployDir
try {
    if (-not $SkipBuild) {
        Write-Host ''
        Write-Host '=== [1/3] docker compose build ===' -ForegroundColor Cyan
        Invoke-Compose @('build')
    }
    else {
        Write-Host ''
        Write-Host '=== [1/3] build skipped (-SkipBuild) ===' -ForegroundColor Yellow
    }

    Write-Host ''
    Write-Host '=== [2/3] docker compose up -d ===' -ForegroundColor Cyan
    Invoke-Compose @('up', '-d')

    Write-Host ''
    Write-Host ("=== [3/3] waiting for /actuator/health (max {0}s) ===" -f $TimeoutSeconds) -ForegroundColor Cyan

    $startedAt = Get-Date
    $deadline = $startedAt.AddSeconds($TimeoutSeconds)
    $state = @{}
    $elapsed = @{}
    foreach ($name in $services.Keys) {
        $state[$name] = 'PENDING'
        $elapsed[$name] = $null
    }

    while ((Get-Date) -lt $deadline) {
        $allUp = $true
        foreach ($name in $services.Keys) {
            if ($state[$name] -eq 'UP') { continue }
            $allUp = $false
            if (Test-HealthEndpoint -Port $services[$name]) {
                $state[$name] = 'UP'
                $elapsed[$name] = [math]::Round(((Get-Date) - $startedAt).TotalSeconds, 1)
            }
        }
        if ($allUp) { break }
        Start-Sleep -Seconds 3
    }

    foreach ($name in $services.Keys) {
        if ($state[$name] -ne 'UP') {
            $state[$name] = 'DOWN'
            $elapsed[$name] = [math]::Round(((Get-Date) - $startedAt).TotalSeconds, 1)
        }
    }

    Write-Host ''
    $rows = foreach ($name in $services.Keys) {
        $suffix = if ($state[$name] -eq 'UP') { '' } else { ' (not ready)' }
        [pscustomobject]@{
            Service = $name
            Port    = $services[$name]
            Health  = $state[$name] + $suffix
            Seconds = $elapsed[$name]
        }
    }
    $rows | Format-Table -AutoSize | Out-String | Write-Host

    $down = @($services.Keys | Where-Object { $state[$_] -ne 'UP' })
    if ($down.Count -eq 0) {
        Write-Host ("all {0} services are UP" -f $services.Count) -ForegroundColor Green
        Write-Host '  web      : http://localhost/'
        Write-Host '  gateway  : http://localhost:8080/actuator/health'
        Write-Host '  nacos    : http://localhost:8848/nacos/'
        Write-Host ''
        Write-Host 'follow logs: docker compose -f deploy\docker-compose.yml logs -f'
        exit 0
    }
    else {
        Write-Host ("NOT healthy yet: {0}" -f ($down -join ', ')) -ForegroundColor Yellow
        Write-Host 'Inspect: docker compose -f deploy\docker-compose.yml ps'
        Write-Host '         docker compose -f deploy\docker-compose.yml logs --tail=100 <service>'
        Write-Host 'Cold start of 8 JVMs on a 3GB box can exceed 120s; re-run with -TimeoutSeconds 240.'
        exit 1
    }
}
finally {
    Pop-Location
}
