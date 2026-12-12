# smoke-b0.ps1 - B0 skeleton smoke tests (updated for B1 auth)
#   1) every service is registered in Nacos
#   2) every gateway route forwards to the right service (with a token)
#   3) order -> product Feign call works (signed internal call)
#
# 注意：B1 起 /api/** 需要登录，因此这里先用 dev-token 拿令牌再访问。
$ErrorActionPreference = 'Continue'
$pass = 0
$fail = 0

function Check($name, $ok, $detail) {
    if ($ok) { $script:pass++; Write-Host ("[PASS] {0,-34} {1}" -f $name, $detail) -ForegroundColor Green }
    else { $script:fail++; Write-Host ("[FAIL] {0,-34} {1}" -f $name, $detail) -ForegroundColor Red }
}

Write-Host '=== 1. Nacos registration ==='
try {
    $list = Invoke-RestMethod 'http://127.0.0.1:8848/nacos/v1/ns/service/list?pageNo=1&pageSize=50' -TimeoutSec 5
    $expected = @('trade-gateway', 'trade-auth', 'trade-user', 'trade-product', 'trade-order', 'trade-wallet', 'trade-notify', 'trade-file')
    foreach ($svc in $expected) {
        Check "nacos:$svc" ($list.doms -contains $svc) ($list.doms -join ',')
    }
}
catch { Check 'nacos:list' $false $_.Exception.Message }

Write-Host ''
Write-Host '=== 2. gateway routes (authenticated) ==='
$token = $null
try {
    $loginBody = @{ username = 'buyer1'; password = '123456' } | ConvertTo-Json
    $t = Invoke-RestMethod 'http://127.0.0.1:8101/api/auth/login' -Method Post -ContentType 'application/json' -Body $loginBody -TimeoutSec 8
    $token = $t.data.token
} catch { Check 'dev-token' $false $_.Exception.Message }

$routes = [ordered]@{
    '/api/auth/ping'          = 'trade-auth'
    '/api/admin/ping'         = 'trade-user'
    '/api/products/ping'      = 'trade-product'
    '/api/orders/ping'        = 'trade-order'
    '/api/wallet/ping'        = 'trade-wallet'
    '/api/notifications/ping' = 'trade-notify'
}
foreach ($path in $routes.Keys) {
    try {
        $resp = Invoke-WebRequest "http://127.0.0.1:8080$path" -UseBasicParsing -TimeoutSec 8 `
            -Headers @{ Authorization = "Bearer $token" }
        $body = $resp.Content | ConvertFrom-Json
        $svc = $body.data.service
        $trace = $resp.Headers['X-Trace-Id']
        Check "gw$path" ($svc -eq $routes[$path] -and $trace) "$svc traceId=$trace"
    }
    catch { Check "gw$path" $false $_.Exception.Message }
}

Write-Host ''
Write-Host '=== 3. Feign: order -> product (signed) ==='
try {
    $secret = 'dev-only-internal-sign-secret-please-change'
    $ts = [DateTimeOffset]::Now.ToUnixTimeMilliseconds()
    $nonce = [guid]::NewGuid().ToString('N')
    $payload = "GET`n/internal/ping`n3`n$ts`n$nonce`n`n"  # 末尾两段：X-Roles、X-Permissions（本请求均为空）
    $hmac = [System.Security.Cryptography.HMACSHA256]::new([Text.Encoding]::UTF8.GetBytes($secret))
    $sig = ([BitConverter]::ToString($hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes($payload)))).Replace('-', '').ToLower()
    $r = Invoke-RestMethod 'http://127.0.0.1:8104/internal/ping' -TimeoutSec 10 -Headers @{
        'X-User-Id' = '3'; 'X-Timestamp' = "$ts"; 'X-Nonce' = $nonce; 'X-Signature' = $sig; 'X-Trace-Id' = 'smoke-b0-trace'
    }
    Check 'feign:order->product' ($r.data.feignProduct.service -eq 'trade-product') "downstream=$($r.data.feignProduct.service)"
}
catch { Check 'feign:order->product' $false $_.Exception.Message }

Write-Host ''
Write-Host ("RESULT: PASS={0} FAIL={1}" -f $pass, $fail)
if ($fail -gt 0) { exit 1 }
