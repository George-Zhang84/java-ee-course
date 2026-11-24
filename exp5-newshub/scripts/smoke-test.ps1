# NewsHub API smoke test.
# Prerequisite: backend is running at http://localhost:8080
# Usage: .\scripts\smoke-test.ps1
$ErrorActionPreference = 'Stop'
$base = 'http://127.0.0.1:8080'
$passed = 0
$failed = 0

function Check($name, $block) {
    try {
        $result = & $block
        if ($null -eq $result) { throw 'Empty response' }
        Write-Host "[PASS] $name" -ForegroundColor Green
        $script:passed++
        return $result
    } catch {
        Write-Host "[FAIL] $name -> $($_.Exception.Message)" -ForegroundColor Red
        $script:failed++
        return $null
    }
}

$login = Check 'Admin login' {
    $body = @{ username = 'admin'; password = 'Admin@123456' } | ConvertTo-Json
    $resp = Invoke-RestMethod -Method Post -Uri "$base/api/auth/login" `
        -ContentType 'application/json; charset=utf-8' -Body $body
    if ($resp.code -ne 0) { throw $resp.message }
    $resp.data
}
if ($null -eq $login) { exit 1 }
$headers = @{ Authorization = "Bearer $($login.token)" }

Check 'Public news list' {
    $resp = Invoke-RestMethod -Uri "$base/api/news?page=1&size=5"
    if ($resp.code -ne 0 -or $resp.data.list.Count -eq 0) { throw 'No news' }
    $resp.data
} | Out-Null

Check 'Category list' {
    $resp = Invoke-RestMethod -Uri "$base/api/categories"
    if ($resp.data.Count -lt 1) { throw 'No categories' }
    $resp.data
} | Out-Null

Check 'Hot ranking' {
    $resp = Invoke-RestMethod -Uri "$base/api/news/hot?limit=5"
    if ($resp.code -ne 0) { throw $resp.message }
    $resp.data
} | Out-Null

Check 'Public crawl status' {
    $resp = Invoke-RestMethod -Uri "$base/api/stats/crawl"
    if ($resp.data.newsTotal -lt 1) { throw 'newsTotal is zero' }
    $resp.data
} | Out-Null

Check 'Admin dashboard' {
    $resp = Invoke-RestMethod -Uri "$base/api/admin/dashboard" -Headers $headers
    if ($resp.code -ne 0) { throw $resp.message }
    $resp.data
} | Out-Null

Check 'Thread pool metrics' {
    $resp = Invoke-RestMethod -Uri "$base/api/admin/metrics" -Headers $headers
    if ($resp.data.pools.Count -ne 5) { throw 'Expected 5 pools' }
    $resp.data
} | Out-Null

Write-Host ""
Write-Host "Passed: $passed, Failed: $failed" -ForegroundColor $(if ($failed -eq 0) { 'Green' } else { 'Red' })
if ($failed -gt 0) { exit 1 }
