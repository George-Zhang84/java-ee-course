# smoke-b4.ps1 - wallet domain acceptance (B4)
#   1) balance migrated from sys_user to wallet_account
#   2) recharge + wallet log
#   3) internal idempotent deduct (same key deducts once)
#   4) insufficient balance -> 2004
#   5) internal credit
#   6) sequential over-deduct never goes negative
#   7) admin user list shows balance via Feign
#   8) auth /me no longer carries balance (migrated)
$ErrorActionPreference = 'Continue'
$gw = 'http://127.0.0.1:8080'
$direct = 'http://127.0.0.1:8101'
$secret = 'dev-only-internal-sign-secret-please-change'
$pass = 0
$fail = 0

function Check($name, $ok, $detail) {
    if ($ok) { $script:pass++; Write-Host ("[PASS] {0,-46} {1}" -f $name, $detail) -ForegroundColor Green }
    else { $script:fail++; Write-Host ("[FAIL] {0,-46} {1}" -f $name, $detail) -ForegroundColor Red }
}

function Api($base, $method, $path, $token, $bodyObj) {
    $headers = @{}
    if ($token) { $headers['Authorization'] = "Bearer $token" }
    $params = @{ Uri = "$base$path"; Method = $method; Headers = $headers; UseBasicParsing = $true; TimeoutSec = 15 }
    if ($null -ne $bodyObj) {
        $params['ContentType'] = 'application/json'
        $params['Body'] = ($bodyObj | ConvertTo-Json -Compress)
    }
    try {
        $r = Invoke-WebRequest @params
        return @{ status = $r.StatusCode; body = ($r.Content | ConvertFrom-Json) }
    }
    catch {
        $st = $null
        try { $st = $_.Exception.Response.StatusCode.value__ } catch {}
        $b = $null
        try { $b = $_.ErrorDetails.Message | ConvertFrom-Json } catch {}
        return @{ status = $st; body = $b }
    }
}

function Login($username, $password) {
    $r = Api $direct 'POST' '/api/auth/login' $null @{ username = $username; password = $password }
    if ($r.body.code -eq 0) { return $r.body.data.token }
    return $null
}

function Sign($method, $path, $userId, $roles = '', $permissions = '') {
    $ts = [DateTimeOffset]::Now.ToUnixTimeMilliseconds()
    $nonce = [guid]::NewGuid().ToString('N')
    $payload = "$method`n$path`n$userId`n$ts`n$nonce`n$roles`n$permissions"
    $hmac = [System.Security.Cryptography.HMACSHA256]::new([Text.Encoding]::UTF8.GetBytes($secret))
    $sig = ([BitConverter]::ToString($hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes($payload)))).Replace('-', '').ToLower()
    return @{ userId = $userId; ts = $ts; nonce = $nonce; sig = $sig }
}

function SignedPost($path, $userId, $bodyObj) {
    $s = Sign 'POST' $path $userId
    $headers = @{
        'X-User-Id' = "$userId"; 'X-Timestamp' = "$($s.ts)"; 'X-Nonce' = $s.nonce; 'X-Signature' = $s.sig
        'Content-Type' = 'application/json'
    }
    try {
        $r = Invoke-WebRequest "http://127.0.0.1:8106$path" -Method Post -Headers $headers -Body ($bodyObj | ConvertTo-Json -Compress) -UseBasicParsing -TimeoutSec 15
        return @{ status = $r.StatusCode; body = ($r.Content | ConvertFrom-Json) }
    }
    catch {
        $b = $null
        try { $b = $_.ErrorDetails.Message | ConvertFrom-Json } catch {}
        return @{ status = $_.Exception.Response.StatusCode.value__; body = $b }
    }
}

Write-Host '=== 0. reset fixtures ==='
foreach ($f in @('10-user-schema.sql', '11-user-data.sql', '30-wallet-schema.sql', '31-wallet-data.sql')) {
    Start-Process -FilePath 'docker' -ArgumentList @('exec','-i','mysql-rbac','mysql','-uroot','-p123456','--default-character-set=utf8mb4') -RedirectStandardInput "F:\Code\java-ee-course\final-microservices\sql\$f" -NoNewWindow -Wait | Out-Null
}
Write-Host 'user_db + wallet_db reset'

$buyer1 = Login 'buyer1' '123456'
$admin = Login 'admin' '123456'
Check 'tokens issued' ($buyer1 -and $admin) 'ok'

Write-Host ''
Write-Host '=== 1. migrated balance ==='
$r = Api $gw 'GET' '/api/wallet' $buyer1 $null
Check 'balance = 1200 (migrated)' ($r.body.code -eq 0 -and $r.body.data.balance -eq 1200) "balance=$($r.body.data.balance)"
Check 'income/expense = 0' ($r.body.data.totalIncome -eq 0 -and $r.body.data.totalExpense -eq 0) "in=$($r.body.data.totalIncome) out=$($r.body.data.totalExpense)"

Write-Host ''
Write-Host '=== 2. recharge ==='
$r = Api $gw 'POST' '/api/wallet/recharge' $buyer1 @{ amount = 100 }
Check 'recharge 100' ($r.body.code -eq 0) "code=$($r.body.code)"
$r = Api $gw 'GET' '/api/wallet' $buyer1 $null
Check 'balance = 1300' ($r.body.data.balance -eq 1300) "balance=$($r.body.data.balance)"
$r = Api $gw 'GET' '/api/wallet/logs' $buyer1 $null
$log = @($r.body.data.records)[0]
Check 'log written' ($r.body.data.total -eq 1 -and $log.type -eq 'RECHARGE' -and $log.typeText -eq '充值' -and $log.amount -eq 100 -and $log.balanceAfter -eq 1300) "type=$($log.type)/$($log.typeText) amount=$($log.amount) after=$($log.balanceAfter)"
$r = Api $gw 'POST' '/api/wallet/recharge' $buyer1 @{ amount = -5 }
Check 'negative recharge -> 1001' ($r.body.code -eq 1001) "code=$($r.body.code)"

Write-Host ''
Write-Host '=== 3. idempotent deduct ==='
$body = @{ userId = 3; amount = 50; type = 'PAY'; bizType = 'ORDER'; bizId = 9001; idemKey = 'b4-test-pay-1'; remark = '测试扣款' }
$r = SignedPost '/internal/wallet/deduct' 3 $body
Check 'deduct 50 ok' ($r.body.code -eq 0) "code=$($r.body.code)"
$r = SignedPost '/internal/wallet/deduct' 3 $body
Check 'duplicate idemKey ok' ($r.body.code -eq 0) "code=$($r.body.code)"
$r = Api $gw 'GET' '/api/wallet' $buyer1 $null
Check 'balance = 1250 (deducted once)' ($r.body.data.balance -eq 1250) "balance=$($r.body.data.balance)"

Write-Host ''
Write-Host '=== 4. insufficient balance ==='
$body2 = @{ userId = 3; amount = 99999; type = 'PAY'; bizType = 'ORDER'; bizId = 9002; idemKey = 'b4-test-pay-2' }
$r = SignedPost '/internal/wallet/deduct' 3 $body2
Check 'insufficient -> 2004' ($r.body.code -eq 2004) "code=$($r.body.code) msg=$($r.body.message)"

Write-Host ''
Write-Host '=== 5. internal credit ==='
$body3 = @{ userId = 3; amount = 30; type = 'INCOME'; bizType = 'ORDER'; bizId = 9001; idemKey = 'b4-test-income-1' }
$r = SignedPost '/internal/wallet/credit' 3 $body3
Check 'credit 30 ok' ($r.body.code -eq 0) "code=$($r.body.code)"
$r = Api $gw 'GET' '/api/wallet' $buyer1 $null
Check 'balance = 1280' ($r.body.data.balance -eq 1280) "balance=$($r.body.data.balance)"
$r = Api $gw 'GET' '/api/wallet/logs' $buyer1 $null
Check '3 logs with typeText' ($r.body.data.total -eq 3) "total=$($r.body.data.total)"

Write-Host ''
Write-Host '=== 6. no over-deduct under sequential pressure ==='
# 余额 1280，每次扣 200：前 6 次成功（1200），第 7 次必须失败
$okCount = 0
for ($i = 1; $i -le 7; $i++) {
    $b = @{ userId = 3; amount = 200; type = 'PAY'; bizType = 'ORDER'; bizId = 9100 + $i; idemKey = "b4-stress-$i" }
    $res = SignedPost '/internal/wallet/deduct' 3 $b
    if ($res.body.code -eq 0) { $okCount++ }
}
$r = Api $gw 'GET' '/api/wallet' $buyer1 $null
Check '6 succeeded, 1 rejected' ($okCount -eq 6) "okCount=$okCount"
Check 'balance = 80, never negative' ($r.body.data.balance -eq 80) "balance=$($r.body.data.balance)"

Write-Host ''
Write-Host '=== 7. admin list shows balance (via Feign) ==='
$r = Api $gw 'GET' '/api/admin/users?page=1&size=10' $admin $null
$buyer1Row = @($r.body.data.records | Where-Object { $_.username -eq 'buyer1' })[0]
Check 'admin sees buyer1 balance 80' ($buyer1Row.balance -eq 80) "balance=$($buyer1Row.balance)"

Write-Host ''
Write-Host '=== 8. auth /me no longer returns balance ==='
$r = Api $gw 'GET' '/api/auth/me' $buyer1 $null
Check 'me.balance is null' ($r.body.code -eq 0 -and $null -eq $r.body.data.balance) "balance=$($r.body.data.balance)"

Write-Host ''
Write-Host '=== 9. restore fixtures ==='
foreach ($f in @('10-user-schema.sql', '11-user-data.sql', '30-wallet-schema.sql', '31-wallet-data.sql')) {
    Start-Process -FilePath 'docker' -ArgumentList @('exec','-i','mysql-rbac','mysql','-uroot','-p123456','--default-character-set=utf8mb4') -RedirectStandardInput "F:\Code\java-ee-course\final-microservices\sql\$f" -NoNewWindow -Wait | Out-Null
}
$r = Api $gw 'GET' '/api/wallet' (Login 'buyer1' '123456') $null
Check 'fixture restored (1200)' ($r.body.data.balance -eq 1200) "balance=$($r.body.data.balance)"

Write-Host ''
Write-Host ("RESULT: PASS={0} FAIL={1}" -f $pass, $fail)
if ($fail -gt 0) { exit 1 }
