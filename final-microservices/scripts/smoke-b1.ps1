# smoke-b1.ps1 - B1 security smoke tests
#   1) whitelist / protected endpoints
#   2) JWT issuance + gateway injection + downstream restore
#   3) forged identity headers are stripped
#   4) internal endpoints reject unsigned calls
#   5) signed call + Feign identity propagation
#   6) traceId propagation end to end
#   7) CORS preflight
$ErrorActionPreference = 'Continue'
$pass = 0
$fail = 0
$gw = 'http://127.0.0.1:8080'
$secret = 'dev-only-internal-sign-secret-please-change'

function Check($name, $ok, $detail) {
    if ($ok) { $script:pass++; Write-Host ("[PASS] {0,-42} {1}" -f $name, $detail) -ForegroundColor Green }
    else { $script:fail++; Write-Host ("[FAIL] {0,-42} {1}" -f $name, $detail) -ForegroundColor Red }
}

function Sign($method, $path, $userId, $roles = '', $permissions = '') {
    $ts = [DateTimeOffset]::Now.ToUnixTimeMilliseconds()
    $nonce = [guid]::NewGuid().ToString('N')
    $payload = "$method`n$path`n$userId`n$ts`n$nonce`n$roles`n$permissions"
    $hmac = [System.Security.Cryptography.HMACSHA256]::new([Text.Encoding]::UTF8.GetBytes($secret))
    $hash = $hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes($payload))
    $sig = ([BitConverter]::ToString($hash)).Replace('-', '').ToLower()
    return @{ userId = $userId; ts = $ts; nonce = $nonce; sig = $sig }
}

Write-Host '=== 1. protected endpoint without token ==='
try {
    Invoke-WebRequest "$gw/api/wallet/ping" -UseBasicParsing -TimeoutSec 8 | Out-Null
    Check 'no-token -> 401' $false 'unexpected 200'
}
catch {
    $resp = $_.Exception.Response
    $body = $null
    try { $body = $_.ErrorDetails.Message | ConvertFrom-Json } catch {}
    Check 'no-token -> 401' ($resp.StatusCode.value__ -eq 401 -and $body.code -eq 1002) "http=$($resp.StatusCode.value__) code=$($body.code)"
}

Write-Host ''
Write-Host '=== 2. issue token (direct auth:8101) ==='
$token = $null
try {
    $loginBody = @{ username = 'buyer1'; password = '123456' } | ConvertTo-Json
    $t = Invoke-RestMethod 'http://127.0.0.1:8101/api/auth/login' -Method Post -ContentType 'application/json' -Body $loginBody -TimeoutSec 8
    $token = $t.data.token
    Check 'login token issued' ($null -ne $token -and $token.Length -gt 50) "len=$($token.Length)"
}
catch { Check 'login token issued' $false $_.Exception.Message }

Write-Host ''
Write-Host '=== 3. gateway injects identity ==='
try {
    $r = Invoke-RestMethod "$gw/api/auth/ping" -Headers @{ Authorization = "Bearer $token" } -TimeoutSec 8
    $d = $r.data
    Check 'authenticated' ($d.authenticated -eq $true) "authenticated=$($d.authenticated)"
    Check 'userId restored' ($d.userId -eq 3) "userId=$($d.userId) username=$($d.username)"
    Check 'roles restored' ($d.roles -contains 'USER') ($d.roles -join ',')
    Check 'permissions restored' ($d.permissions -contains 'order:pay') (($d.permissions | Select-Object -First 3) -join ',')
}
catch { Check 'gateway injects identity' $false $_.Exception.Message }

Write-Host ''
Write-Host '=== 4. forged X-User-Id must not win ==='
try {
    $r = Invoke-RestMethod "$gw/api/auth/ping" -Headers @{ Authorization = "Bearer $token"; 'X-User-Id' = '999'; 'X-Roles' = 'ADMIN' } -TimeoutSec 8
    Check 'forged header stripped' ($r.data.userId -eq 3 -and -not ($r.data.roles -contains 'ADMIN')) "userId=$($r.data.userId) roles=$($r.data.roles -join ',')"
}
catch { Check 'forged header stripped' $false $_.Exception.Message }

Write-Host ''
Write-Host '=== 5. tampered token ==='
try {
    $bad = $token.Substring(0, $token.Length - 3) + 'abc'
    Invoke-WebRequest "$gw/api/wallet/ping" -Headers @{ Authorization = "Bearer $bad" } -UseBasicParsing -TimeoutSec 8 | Out-Null
    Check 'tampered -> 401' $false 'unexpected 200'
}
catch { Check 'tampered -> 401' ($_.Exception.Response.StatusCode.value__ -eq 401) "http=$($_.Exception.Response.StatusCode.value__)" }

Write-Host ''
Write-Host '=== 6. internal endpoint rejects unsigned ==='
try {
    Invoke-WebRequest 'http://127.0.0.1:8104/internal/ping' -UseBasicParsing -TimeoutSec 8 | Out-Null
    Check 'unsigned /internal -> 401' $false 'unexpected 200'
}
catch { Check 'unsigned /internal -> 401' ($_.Exception.Response.StatusCode.value__ -eq 401) "http=$($_.Exception.Response.StatusCode.value__)" }

Write-Host ''
Write-Host '=== 7. signed call + Feign identity propagation ==='
try {
    $s = Sign 'GET' '/internal/ping' 3 'USER,SELLER'
    $headers = @{
        'X-User-Id'     = '3'
        'X-Username'    = 'buyer1'
        'X-Roles'       = 'USER,SELLER'
        'X-Timestamp'   = "$($s.ts)"
        'X-Nonce'       = $s.nonce
        'X-Signature'   = $s.sig
        'X-Trace-Id'    = 'b1-trace-0001'
    }
    $r = Invoke-RestMethod 'http://127.0.0.1:8104/internal/ping' -Headers $headers -TimeoutSec 10
    $d = $r.data
    Check 'order sees user' ($d.authenticated -eq $true -and $d.callerUserId -eq 3) "callerUserId=$($d.callerUserId)"
    Check 'feign downstream ok' ($null -ne $d.feignProduct) "product=$($d.feignProduct.service)"
    Check 'feign sees user' ($d.feignProduct.callerUserId -eq 3) "product.callerUserId=$($d.feignProduct.callerUserId)"
    Check 'traceId propagated' ($d.feignProduct.traceId -eq 'b1-trace-0001') "product.traceId=$($d.feignProduct.traceId)"
}
catch { Check 'signed call' $false $_.Exception.Message }

Write-Host ''
Write-Host '=== 8. bad signature rejected ==='
try {
    $s = Sign 'GET' '/internal/ping' 3
    Invoke-WebRequest 'http://127.0.0.1:8104/internal/ping' -UseBasicParsing -TimeoutSec 8 -Headers @{
        'X-User-Id' = '3'; 'X-Timestamp' = "$($s.ts)"; 'X-Nonce' = $s.nonce; 'X-Signature' = ('0' * 64)
    } | Out-Null
    Check 'bad signature -> 401' $false 'unexpected 200'
}
catch { Check 'bad signature -> 401' ($_.Exception.Response.StatusCode.value__ -eq 401) "http=$($_.Exception.Response.StatusCode.value__)" }

Write-Host ''
Write-Host '=== 9. CORS preflight ==='
try {
    $r = Invoke-WebRequest "$gw/api/auth/login" -Method Options -UseBasicParsing -TimeoutSec 8 -Headers @{
        Origin = 'http://localhost:5173'
        'Access-Control-Request-Method' = 'POST'
        'Access-Control-Request-Headers' = 'authorization,content-type'
    }
    Check 'cors preflight' ($r.StatusCode -eq 200 -and $r.Headers['Access-Control-Allow-Origin']) "status=$($r.StatusCode) allowOrigin=$($r.Headers['Access-Control-Allow-Origin'])"
}
catch { Check 'cors preflight' $false $_.Exception.Message }

Write-Host ''
Write-Host ("RESULT: PASS={0} FAIL={1}" -f $pass, $fail)
if ($fail -gt 0) { exit 1 }
