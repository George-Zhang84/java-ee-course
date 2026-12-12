# run-all.ps1 - run every acceptance script in order and summarise the result
# Usage: powershell -NoProfile -ExecutionPolicy Bypass -File scripts\run-all.ps1
$scripts = @(
    'smoke-b0.ps1', 'smoke-b1.ps1', 'smoke-b2a.ps1', 'smoke-b2b.ps1',
    'smoke-b3a.ps1', 'smoke-b3b.ps1', 'smoke-b4.ps1', 'smoke-b5a.ps1',
    'smoke-b5b.ps1', 'smoke-b5c.ps1', 'smoke-b6.ps1', 'smoke-b8-revoke.ps1', 'smoke-b1-rate.ps1'
)
$dir = $PSScriptRoot
$results = @()
$totalPass = 0
$totalFail = 0
$start = Get-Date

foreach ($s in $scripts) {
    $path = Join-Path $dir $s
    Write-Host ''
    Write-Host ("########## {0} ##########" -f $s) -ForegroundColor Cyan
    $out = & powershell -NoProfile -ExecutionPolicy Bypass -File $path 2>&1
    $out | Where-Object { $_ -notmatch 'insecure' } | ForEach-Object { Write-Host $_ }
    $line = ($out | Where-Object { $_ -match '^RESULT: PASS=(\d+) FAIL=(\d+)' } | Select-Object -Last 1)
    $p = 0; $f = 0
    if ($line -match 'PASS=(\d+) FAIL=(\d+)') {
        $p = [int]$Matches[1]
        $f = [int]$Matches[2]
    } else {
        # 少数脚本（如限流用例）只打印 [PASS]/[FAIL] 行，没有 RESULT 汇总
        $p = @($out | Where-Object { "$_".Contains("[PASS]") }).Count
        $f = @($out | Where-Object { "$_".Contains("[FAIL]") }).Count
        if ($p -eq 0) { $f = 1 }
    }
    $totalPass += $p
    $totalFail += $f
    $results += [pscustomobject]@{ Script = $s; Pass = $p; Fail = $f }
}

$elapsed = (Get-Date) - $start
Write-Host ''
Write-Host '================ SUMMARY ================'
$results | Format-Table -AutoSize
Write-Host ("TOTAL: PASS={0} FAIL={1}  elapsed={2:n1} min" -f $totalPass, $totalFail, $elapsed.TotalMinutes)
if ($totalFail -gt 0) { exit 1 }
