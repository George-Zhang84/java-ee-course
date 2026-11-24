# Initialize the exp5_news database on Windows PowerShell.
# Usage: .\scripts\init-db.ps1
$ErrorActionPreference = 'Stop'
$container = 'mysql-rbac'
$rootPassword = '123456'
$projectRoot = Split-Path -Parent $PSScriptRoot
$sqlDir = Join-Path $projectRoot 'sql'

Write-Host "==> Start MySQL container: $container" -ForegroundColor Cyan
docker start $container | Out-Null

Write-Host "==> Copy SQL files into container" -ForegroundColor Cyan
docker cp $sqlDir "${container}:/tmp/newshub-sql" | Out-Null

Write-Host "==> Run 01-schema.sql" -ForegroundColor Cyan
docker exec $container sh -c "mysql -uroot -p$rootPassword < /tmp/newshub-sql/01-schema.sql"

Write-Host "==> Run 02-seed.sql" -ForegroundColor Cyan
docker exec $container sh -c "mysql -uroot -p$rootPassword < /tmp/newshub-sql/02-seed.sql"

Write-Host "==> Database exp5_news is ready" -ForegroundColor Green
docker exec $container mysql -uroot -p$rootPassword -e "use exp5_news; show tables;"
