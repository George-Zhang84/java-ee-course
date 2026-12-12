# smoke-b6.ps1 - notification service + outbox delivery (B6)
#   1) order events travel order -> outbox -> notify within one relay cycle
#   2) each recipient only sees its own messages
#   3) unread count / mark read / read all
#   4) all outbox rows end as SENT
#   5) re-delivering the same event is idempotent (no duplicate notification)
$ErrorActionPreference = 'Continue'
$gw = 'http://127.0.0.1:8080'
$direct = 'http://127.0.0.1:8101'
$pass = 0
$fail = 0

function Check($name, $ok, $detail) {
    if ($ok) { $script:pass++; Write-Host ("[PASS] {0,-50} {1}" -f $name, $detail) -ForegroundColor Green }
    else { $script:fail++; Write-Host ("[FAIL] {0,-50} {1}" -f $name, $detail) -ForegroundColor Red }
}

function Api($base, $method, $path, $token, $bodyObj) {
    $headers = @{}
    if ($token) { $headers['Authorization'] = "Bearer $token" }
    $params = @{ Uri = "$base$path"; Method = $method; Headers = $headers; UseBasicParsing = $true; TimeoutSec = 25 }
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

function Sql($q) {
    return (docker exec mysql-rbac mysql -uroot -p123456 -N -e $q 2>$null)
}

function WaitNotify($token, $keyword, $seconds) {
    for ($i = 0; $i -lt ($seconds / 5); $i++) {
        Start-Sleep -Seconds 5
        $r = Api $gw 'GET' '/api/notifications?page=1&size=50' $token $null
        if ($r.body.code -eq 0) {
            $hit = $r.body.data.records | Where-Object { $_.title -like "*$keyword*" -or $_.content -like "*$keyword*" }
            if ($hit) { return $true }
        }
    }
    return $false
}

Write-Host '=== 0. reset fixtures ==='
$files = @('10-user-schema.sql','11-user-data.sql','20-product-schema.sql','21-product-data.sql',
           '30-wallet-schema.sql','31-wallet-data.sql','40-order-schema.sql','41-order-data.sql',
           '50-notify-schema.sql','51-notify-data.sql')
foreach ($f in $files) {
    Start-Process -FilePath 'docker' -ArgumentList @('exec','-i','mysql-rbac','mysql','-uroot','-p123456','--default-character-set=utf8mb4') -RedirectStandardInput "F:\Code\java-ee-course\final-microservices\sql\$f" -NoNewWindow -Wait | Out-Null
}
Write-Host 'fixtures reset'

$buyer1 = Login 'buyer1' '123456'
$seller1 = Login 'seller1' '123456'
Check 'tokens issued' ($buyer1 -and $seller1) 'ok'

Write-Host ''
Write-Host '=== 0.5 wait for the seeded overdue order to be swept ==='
# 41-order-data.sql seeds an UNPAID order created 20 minutes ago; the timeout task will cancel it
# within one scan cycle. Wait for that to finish first, otherwise its ORDER_TIMEOUT notifications
# would land in the middle of our idempotency measurement window.
$swept = $false
for ($i = 0; $i -lt 24; $i++) {
    $st = (Sql "SELECT status FROM order_db.`order` WHERE id=2;").Trim()
    if ($st -eq 'CANCELLED') { $swept = $true; break }
    Start-Sleep -Seconds 5
}
Check 'seeded overdue order swept' $swept "status=$st"
Start-Sleep -Seconds 20
$pending = (Sql "SELECT COUNT(*) FROM order_db.outbox_message WHERE status<>'SENT';").Trim()
Check 'quiet before business flow' ($pending -eq '0') "pending=$pending"

Write-Host ''
Write-Host '=== 1. create order -> seller notified ==='
$r = Api $gw 'POST' '/api/orders' $buyer1 @{ productId = 2 }
$orderId = $r.body.data.id
Check 'order created' ($r.body.code -eq 0) "orderId=$orderId"
$ok = WaitNotify $seller1 '新的订单' 60
Check 'seller got ORDER_CREATED within 60s' $ok 'order -> outbox -> notify'

Write-Host ''
Write-Host '=== 2. pay -> both parties notified ==='
$r = Api $gw 'POST' "/api/orders/$orderId/pay" $buyer1 $null
Check 'pay ok' ($r.body.code -eq 0) "code=$($r.body.code)"
$ok = WaitNotify $seller1 '订单已支付' 60
Check 'seller got ORDER_PAID' $ok 'ok'
$ok = WaitNotify $buyer1 '支付成功' 60
Check 'buyer got ORDER_PAID' $ok 'ok'

Write-Host ''
Write-Host '=== 3. ship / confirm notifications ==='
$r = Api $gw 'POST' "/api/orders/$orderId/ship" $seller1 $null
Check 'ship ok' ($r.body.code -eq 0) "code=$($r.body.code)"
$ok = WaitNotify $buyer1 '发货' 60
Check 'buyer got ORDER_SHIPPED' $ok 'ok'
$r = Api $gw 'POST' "/api/orders/$orderId/confirm" $buyer1 $null
Check 'confirm ok' ($r.body.code -eq 0) "code=$($r.body.code)"
$ok = WaitNotify $seller1 '确认收货' 60
Check 'seller got ORDER_COMPLETED' $ok 'ok'

Write-Host ''
Write-Host '=== 4. unread count / mark read ==='
$r = Api $gw 'GET' '/api/notifications/unread-count' $seller1 $null
$unreadBefore = $r.body.data.count
Check 'seller unread count > 0' ($unreadBefore -gt 0) "unread=$unreadBefore"

$r = Api $gw 'GET' '/api/notifications/unread?limit=5' $seller1 $null
Check 'latest unread list capped' ($r.body.code -eq 0 -and $r.body.data.Count -le 5) "count=$($r.body.data.Count)"

$r = Api $gw 'GET' '/api/notifications?page=1&size=10' $seller1 $null
Check 'notification page' ($r.body.code -eq 0 -and $r.body.data.total -ge 1) "total=$($r.body.data.total)"
$firstId = $r.body.data.records[0].id
Check 'first row has id and unread flag' ($firstId -gt 0 -and $null -ne $r.body.data.records[0].readFlag) "id=$firstId readFlag=$($r.body.data.records[0].readFlag)"

$r = Api $gw 'PUT' "/api/notifications/$firstId/read" $seller1 $null
Check 'mark one read' ($r.body.code -eq 0) "code=$($r.body.code)"
$r = Api $gw 'GET' '/api/notifications/unread-count' $seller1 $null
Check 'unread decreased by 1' ($r.body.data.count -eq ($unreadBefore - 1)) "unread=$($r.body.data.count) before=$unreadBefore"

$r = Api $gw 'PUT' '/api/notifications/read-all' $seller1 $null
Check 'mark all read' ($r.body.code -eq 0) "code=$($r.body.code)"
$r = Api $gw 'GET' '/api/notifications/unread-count' $seller1 $null
Check 'unread is 0' ($r.body.data.count -eq 0) "unread=$($r.body.data.count)"

Write-Host ''
Write-Host '=== 5. gateway guards /api/notifications ==='
$r = Api $gw 'GET' '/api/notifications' $null $null
Check 'anonymous access -> 401' ($r.status -eq 401) "status=$($r.status)"

Write-Host ''
Write-Host '=== 6. outbox fully delivered ==='
$pending = (Sql "SELECT COUNT(*) FROM order_db.outbox_message WHERE status<>'SENT';").Trim()
Check 'no pending outbox rows' ($pending -eq '0') "pending=$pending"
$sent = (Sql "SELECT COUNT(*) FROM order_db.outbox_message WHERE status='SENT';").Trim()
Check 'outbox rows delivered' ([int]$sent -ge 4) "sent=$sent"
$dup = (Sql "SELECT COUNT(*) FROM notify_db.consumed_event;").Trim()
Check 'consumed_event ledger written' ([int]$dup -ge 4) "consumed=$dup"

Write-Host ''
Write-Host '=== 7. idempotent re-delivery ==='
$before = [int]((Sql "SELECT COUNT(*) FROM notify_db.notification;").Trim())
$msgId = (Sql "SELECT id FROM order_db.outbox_message WHERE status='SENT' ORDER BY id LIMIT 1;").Trim()
docker exec mysql-rbac mysql -uroot -p123456 -N -e "UPDATE order_db.outbox_message SET status='PENDING', next_retry_time=NOW() WHERE id=$msgId;" 2>$null | Out-Null
Start-Sleep -Seconds 25
$after = [int]((Sql "SELECT COUNT(*) FROM notify_db.notification;").Trim())
Check 're-delivery produced no duplicate' ($after -eq $before) "before=$before after=$after"
$status = (Sql "SELECT status FROM order_db.outbox_message WHERE id=$msgId;").Trim()
Check 're-delivered message back to SENT' ($status -eq 'SENT') "status=$status"

Write-Host ''
Write-Host '=== 8. restore fixtures ==='
foreach ($f in $files) {
    Start-Process -FilePath 'docker' -ArgumentList @('exec','-i','mysql-rbac','mysql','-uroot','-p123456','--default-character-set=utf8mb4') -RedirectStandardInput "F:\Code\java-ee-course\final-microservices\sql\$f" -NoNewWindow -Wait | Out-Null
}
$n = (Sql "SELECT COUNT(*) FROM notify_db.notification;").Trim()
Check 'fixture restored: 3 notifications' ($n -eq '3') "count=$n"

Write-Host ''
Write-Host ("RESULT: PASS={0} FAIL={1}" -f $pass, $fail)
if ($fail -gt 0) { exit 1 }
