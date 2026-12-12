# smoke-b1-rate.ps1 - verify Sentinel gateway rate limiting on the auth route (5 qps)
$gw = 'http://127.0.0.1:8080'
$ok = 0
$limited = 0
$other = 0
$sampleBody = $null

for ($i = 1; $i -le 25; $i++) {
    try {
        $r = Invoke-WebRequest "$gw/api/auth/ping" -UseBasicParsing -TimeoutSec 5
        if ($r.StatusCode -eq 200) { $ok++ }
    }
    catch {
        $code = $null
        try { $code = $_.Exception.Response.StatusCode.value__ } catch {}
        if ($code -eq 429) {
            $limited++
            if ($null -eq $sampleBody) { $sampleBody = $_.ErrorDetails.Message }
        }
        else { $other++ }
    }
}

Write-Host "ok=$ok limited=$limited other=$other"
if ($sampleBody) { Write-Host "sample429=$sampleBody" }
$pass = ($limited -gt 0 -and $ok -gt 0)
if ($pass) { Write-Host '[PASS] sentinel rate limit triggered' -ForegroundColor Green }
else { Write-Host '[FAIL] sentinel rate limit not triggered' -ForegroundColor Red; exit 1 }
