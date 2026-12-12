# drill-b7.ps1 - fault drills for B7 (the core evidence for the report / demo video)
#   Drill 1: stop wallet   -> pay fails fast, no money moved, retry succeeds after recovery
#   Drill 2: stop Redis    -> gateway auth degrades gracefully (fail-open), login still works
#   Drill 3: stop product  -> create order fails, no dirty order, product stays ON_SALE
#   Drill 4: stop notify   -> pay succeeds, outbox rows stay PENDING, delivered after recovery
#
# Every drill restores what it stopped, so the script can be re-run safely.
$ErrorActionPreference = 'Continue'
$gw = 'http://127.0.0.1:8080'
$direct = 'http://127.0.0.1:8101'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$pass = 0
$fail = 0

function Check($name, $ok, $detail) {
    if ($ok) { $script:pass++; Write-Host ("[PASS] {0,-48} {1}" -f $name, $detail) -ForegroundColor Green }
    else { $script:fail++; Write-Host ("[FAIL] {0,-48} {1}" -f $name, $detail) -ForegroundColor Red }
}

function Api($base, $method, $path, $token, $bodyObj) {
    $headers = @{}
    if ($token) { $headers['Authorization'] = "Bearer $token" }
    $params = @{ Uri = "$base$path"; Method = $method; Headers = $headers; UseBasicParsing = $true; TimeoutSec = 30 }
    if ($null -ne $bodyObj) {
        $params['ContentType'] = 'application/json'
        $params['Body'] = ($bodyObj | ConvertTo-Json -Compress)
    }
    $sw = [Diagnostics.Stopwatch]::StartNew()
    try {
        $r = Invoke-WebRequest @params
        $sw.Stop()
        return @{ status = $r.StatusCode; body = ($r.Content | ConvertFrom-Json); ms = $sw.ElapsedMilliseconds }
    }
    catch {
        $sw.Stop()
        $st = $null
        try { $st = $_.Exception.Response.StatusCode.value__ } catch {}
        $b = $null
        try { $b = $_.ErrorDetails.Message | ConvertFrom-Json } catch {}
        return @{ status = $st; body = $b; ms = $sw.ElapsedMilliseconds }
    }
}

function Login($username, $password) {
    $r = Api $direct 'POST' '/api/auth/login' $null @{ username = $username; password = $password }
    if ($r.body.code -eq 0) { return $r.body.data.token }
    return $null
}

function Sql($q) {
    return (docker exec mysql-rbac mysql -uroot -p123456 -N -e $q 2>$null)
}

function WaitPort($port, $seconds) {
    for ($i = 0; $i -lt ($seconds / 2); $i++) {
        $c = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
        if ($c) { return $true }
        Start-Sleep -Seconds 2
    }
    return $false
}

function StopService($name, $port) {
    $conn = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
    if ($conn) {
        $conn | Select-Object -ExpandProperty OwningProcess -Unique | ForEach-Object { Stop-Process -Id $_ -Force }
        Write-Host ("  stopped {0} (port {1})" -f $name, $port)
    }
    for ($i = 0; $i -lt 15; $i++) {
        if (-not (Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue)) { break }
        Start-Sleep -Seconds 1
    }
}

function StartService($name, $port) {
    & "$root\scripts\start-local.ps1" -Services $name | Out-Null
    $ok = WaitPort $port 90
    Write-Host ("  started {0} -> {1}" -f $name, $ok)
    Start-Sleep -Seconds 8
    return $ok
}

Write-Host '=== 0. reset fixtures ==='
$files = @('10-user-schema.sql','11-user-data.sql','20-product-schema.sql','21-product-data.sql',
           '30-wallet-schema.sql','31-wallet-data.sql','40-order-schema.sql','41-order-data.sql',
           '50-notify-schema.sql','51-notify-data.sql')
foreach ($f in $files) {
    Start-Process -FilePath 'docker' -ArgumentList @('exec','-i','mysql-rbac','mysql','-uroot','-p123456','--default-character-set=utf8mb4') -RedirectStandardInput "$root\sql\$f" -NoNewWindow -Wait | Out-Null
}
$buyer1 = Login 'buyer1' '123456'
$seller1 = Login 'seller1' '123456'
Check 'baseline login' ($buyer1 -and $seller1) 'ok'

# ---------------------------------------------------------------------------
Write-Host ''
Write-Host '=== Drill 1: stop wallet, pay must fail fast and move no money ==='
$r = Api $gw 'POST' '/api/orders' $buyer1 @{ productId = 2 }
$orderId = $r.body.data.id
Check 'order created before drill' ($r.body.code -eq 0) "orderId=$orderId"

StopService 'wallet' 8106
$r = Api $gw 'POST' "/api/orders/$orderId/pay" $buyer1 $null
Check 'pay rejected while wallet down' ($r.body.code -ne 0) "code=$($r.body.code) msg=$($r.body.message)"
Check 'fail fast (< 10s)' ($r.ms -lt 10000) "elapsed=$($r.ms)ms"

$st = (Sql "SELECT status FROM order_db.`order` WHERE id=$orderId;").Trim()
Check 'order still UNPAID (no dirty state)' ($st -eq 'UNPAID') "status=$st"
$bal = (Sql "SELECT balance FROM wallet_db.wallet_account WHERE user_id=3;").Trim()
Check 'buyer balance untouched (1200)' ($bal -match '^1200') "balance=$bal"

StartService 'wallet' 8106 | Out-Null
$r = Api $gw 'POST' "/api/orders/$orderId/pay" $buyer1 $null
Check 'retry after recovery succeeds' ($r.body.code -eq 0) "code=$($r.body.code) msg=$($r.body.message)"
$bal = (Sql "SELECT balance FROM wallet_db.wallet_account WHERE user_id=3;").Trim()
Check 'buyer charged exactly once (1000)' ($bal -match '^1000') "balance=$bal"

# ---------------------------------------------------------------------------
Write-Host ''
Write-Host '=== Drill 2: stop Redis, gateway auth degrades (fail-open) ==='
docker stop redis-trade 2>$null | Out-Null
Start-Sleep -Seconds 3
$r = Api $gw 'GET' '/api/wallet' $buyer1 $null
Check 'authorized request still passes' ($r.body.code -eq 0) "code=$($r.body.code)"
$r = Api $gw 'POST' '/api/auth/login' $null @{ username = 'buyer2'; password = '123456' }
Check 'login still works without Redis' ($r.body.code -eq 0) "code=$($r.body.code)"
$r = Api $gw 'GET' '/api/orders' $null $null
Check 'anonymous still rejected (401)' ($r.status -eq 401) "status=$($r.status)"
docker start redis-trade 2>$null | Out-Null
Start-Sleep -Seconds 5
$r = Api $gw 'GET' '/api/wallet' $buyer1 $null
Check 'redis back, request ok' ($r.body.code -eq 0) "code=$($r.body.code)"

# ---------------------------------------------------------------------------
Write-Host ''
Write-Host '=== Drill 3: stop product, order creation must not leave dirty data ==='
StopService 'product' 8103
$before = [int]((Sql "SELECT COUNT(*) FROM order_db.`order`;").Trim())
$r = Api $gw 'POST' '/api/orders' $buyer1 @{ productId = 6 }
Check 'create order rejected while product down' ($r.body.code -ne 0) "code=$($r.body.code) msg=$($r.body.message)"
$after = [int]((Sql "SELECT COUNT(*) FROM order_db.`order`;").Trim())
Check 'no dirty order inserted' ($after -eq $before) "before=$before after=$after"

StartService 'product' 8103 | Out-Null
$r = Api $gw 'POST' '/api/orders' $buyer1 @{ productId = 6 }
Check 'create order works after recovery' ($r.body.code -eq 0) "code=$($r.body.code) orderId=$($r.body.data.id)"
$drillOrder = $r.body.data.id

# ---------------------------------------------------------------------------
Write-Host ''
Write-Host '=== Drill 4: stop notify, outbox must queue and deliver after recovery ==='
StopService 'notify' 8107
$r = Api $gw 'POST' "/api/orders/$drillOrder/pay" $buyer1 $null
Check 'pay still succeeds without notify' ($r.body.code -eq 0) "code=$($r.body.code)"
Start-Sleep -Seconds 20
$pending = [int]((Sql "SELECT COUNT(*) FROM order_db.outbox_message WHERE status<>'SENT';").Trim())
Check 'outbox rows queued while notify down' ($pending -ge 1) "pending=$pending"

StartService 'notify' 8107 | Out-Null
$delivered = $false
for ($i = 0; $i -lt 12; $i++) {
    Start-Sleep -Seconds 5
    $p = [int]((Sql "SELECT COUNT(*) FROM order_db.outbox_message WHERE status<>'SENT';").Trim())
    if ($p -eq 0) { $delivered = $true; break }
}
Check 'outbox drained after notify recovery' $delivered "pending=$p"
# 用 biz_id 而不是中文标题做断言：标题里的中文经 docker exec 传给 mysql 会被控制台编码破坏
$msg = (Sql "SELECT COUNT(*) FROM notify_db.notification WHERE user_id=6 AND biz_id=$drillOrder;").Trim()
Check 'seller received the queued messages' ([int]$msg -ge 1) "count=$msg"

# ---------------------------------------------------------------------------
Write-Host ''
Write-Host '=== 5. all services healthy again ==='
foreach ($svc in @(@('auth',8101),@('user',8102),@('product',8103),@('order',8104),@('file',8105),@('wallet',8106),@('notify',8107),@('gateway',8080))) {
    $ok = [bool](Get-NetTCPConnection -LocalPort $svc[1] -State Listen -ErrorAction SilentlyContinue)
    Check ("port {0} listening" -f $svc[0]) $ok "port=$($svc[1])"
}
$r = Api $gw 'GET' '/api/wallet' (Login 'buyer1' '123456') $null
Check 'final smoke' ($r.body.code -eq 0) "balance=$($r.body.data.balance)"

Write-Host ''
Write-Host ("RESULT: PASS={0} FAIL={1}" -f $pass, $fail)
if ($fail -gt 0) { exit 1 }
