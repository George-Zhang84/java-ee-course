# smoke-b5a.ps1 - order core flow acceptance (B5a)
#   1) create order -> product LOCKED, order UNPAID
#   2) cannot buy own product / cannot buy locked product
#   3) pay -> buyer debited, seller credited, product SOLD, order PAID
#   4) duplicate pay rejected
#   5) ship / confirm state machine
#   6) cancel -> product back to ON_SALE
#   7) unauthorized ship -> 1003
#   8) outbox events recorded
$ErrorActionPreference = 'Continue'
$gw = 'http://127.0.0.1:8080'
$direct = 'http://127.0.0.1:8101'
$pass = 0
$fail = 0

function Check($name, $ok, $detail) {
    if ($ok) { $script:pass++; Write-Host ("[PASS] {0,-44} {1}" -f $name, $detail) -ForegroundColor Green }
    else { $script:fail++; Write-Host ("[FAIL] {0,-44} {1}" -f $name, $detail) -ForegroundColor Red }
}

function Api($base, $method, $path, $token, $bodyObj) {
    $headers = @{}
    if ($token) { $headers['Authorization'] = "Bearer $token" }
    $params = @{ Uri = "$base$path"; Method = $method; Headers = $headers; UseBasicParsing = $true; TimeoutSec = 20 }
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

Write-Host '=== 0. reset fixtures ==='
foreach ($f in @('10-user-schema.sql','11-user-data.sql','20-product-schema.sql','21-product-data.sql','30-wallet-schema.sql','31-wallet-data.sql','40-order-schema.sql','41-order-data.sql')) {
    Start-Process -FilePath 'docker' -ArgumentList @('exec','-i','mysql-rbac','mysql','-uroot','-p123456','--default-character-set=utf8mb4') -RedirectStandardInput "F:\Code\java-ee-course\final-microservices\sql\$f" -NoNewWindow -Wait | Out-Null
}
Write-Host 'all fixtures reset'

$buyer1 = Login 'buyer1' '123456'
$buyer2 = Login 'buyer2' '123456'
$seller1 = Login 'seller1' '123456'
$seller2 = Login 'seller2' '123456'
Check 'tokens issued' ($buyer1 -and $buyer2 -and $seller1 -and $seller2) 'ok'

Write-Host ''
Write-Host '=== 1. create order ==='
$r = Api $gw 'POST' '/api/orders' $buyer1 @{ productId = 2 }
$order = $r.body.data
$orderId = $order.id
Check 'order created UNPAID' ($r.body.code -eq 0 -and $order.status -eq 'UNPAID') "id=$orderId status=$($order.status) amount=$($order.amount)"
Check 'snapshot filled' ($order.productTitle -eq '机械键盘 青轴 87 键' -and $order.buyerNickname) "title=$($order.productTitle) buyer=$($order.buyerNickname)"
$r = Api $gw 'GET' '/api/products/2' $seller1 $null
Check 'product LOCKED' ($r.body.data.status -eq 'LOCKED') "status=$($r.body.data.status)"

Write-Host ''
Write-Host '=== 2. invalid purchases ==='
$r = Api $gw 'POST' '/api/orders' $seller2 @{ productId = 6 }
Check 'buy own product -> 2001' ($r.body.code -eq 2001) "code=$($r.body.code) msg=$($r.body.message)"
$r = Api $gw 'POST' '/api/orders' $buyer2 @{ productId = 2 }
Check 'locked product -> 2002' ($r.body.code -eq 2002) "code=$($r.body.code) msg=$($r.body.message)"

Write-Host ''
Write-Host '=== 3. pay ==='
$r = Api $gw 'POST' "/api/orders/$orderId/pay" $buyer1 $null
Check 'pay ok' ($r.body.code -eq 0) "code=$($r.body.code) msg=$($r.body.message)"
$r = Api $gw 'GET' '/api/wallet' $buyer1 $null
Check 'buyer 1200 -> 1000' ($r.body.data.balance -eq 1000) "balance=$($r.body.data.balance)"
$r = Api $gw 'GET' '/api/wallet' $seller1 $null
Check 'seller 240 -> 440' ($r.body.data.balance -eq 440) "balance=$($r.body.data.balance)"
$r = Api $gw 'GET' '/api/products/2' $seller1 $null
Check 'product SOLD' ($r.body.data.status -eq 'SOLD') "status=$($r.body.data.status)"
$r = Api $gw 'GET' "/api/orders/$orderId" $buyer1 $null
Check 'order PAID' ($r.body.data.status -eq 'PAID') "status=$($r.body.data.status)"

Write-Host ''
Write-Host '=== 4. duplicate pay ==='
$r = Api $gw 'POST' "/api/orders/$orderId/pay" $buyer1 $null
Check 'duplicate pay -> 2002' ($r.body.code -eq 2002) "code=$($r.body.code)"

Write-Host ''
Write-Host '=== 5. ship / confirm ==='
$r = Api $gw 'POST' "/api/orders/$orderId/ship" $buyer1 $null
Check 'buyer cannot ship -> 1003' ($r.body.code -eq 1003) "code=$($r.body.code)"
$r = Api $gw 'POST' "/api/orders/$orderId/ship" $seller1 $null
Check 'seller ship ok' ($r.body.code -eq 0) "code=$($r.body.code)"
$r = Api $gw 'POST' "/api/orders/$orderId/confirm" $seller1 $null
Check 'seller cannot confirm -> 1003' ($r.body.code -eq 1003) "code=$($r.body.code)"
$r = Api $gw 'POST' "/api/orders/$orderId/confirm" $buyer1 $null
Check 'buyer confirm ok' ($r.body.code -eq 0) "code=$($r.body.code)"
$r = Api $gw 'GET' "/api/orders/$orderId" $buyer1 $null
Check 'order COMPLETED' ($r.body.data.status -eq 'COMPLETED') "status=$($r.body.data.status)"

Write-Host ''
Write-Host '=== 6. cancel ==='
$r = Api $gw 'POST' '/api/orders' $buyer2 @{ productId = 6 }
$cancelId = $r.body.data.id
Check 'order2 created' ($r.body.code -eq 0) "id=$cancelId"
$r = Api $gw 'POST' "/api/orders/$cancelId/cancel" $buyer2 $null
Check 'cancel ok' ($r.body.code -eq 0) "code=$($r.body.code)"
$r = Api $gw 'GET' '/api/products/6' $seller2 $null
Check 'product back to ON_SALE' ($r.body.data.status -eq 'ON_SALE') "status=$($r.body.data.status)"
$r = Api $gw 'GET' "/api/orders/$cancelId" $buyer2 $null
Check 'order CANCELLED' ($r.body.data.status -eq 'CANCELLED') "status=$($r.body.data.status)"

Write-Host ''
Write-Host '=== 7. my orders ==='
$r = Api $gw 'GET' '/api/orders?role=buyer' $buyer1 $null
Check 'buyer order list' ($r.body.code -eq 0 -and $r.body.data.total -ge 1) "total=$($r.body.data.total)"
$r = Api $gw 'GET' '/api/orders?role=seller' $seller1 $null
Check 'seller order list' ($r.body.code -eq 0 -and $r.body.data.total -ge 1) "total=$($r.body.data.total)"

Write-Host ''
Write-Host '=== 8. outbox ==='
$outbox = docker exec mysql-rbac mysql -uroot -p123456 -N -e "SELECT COUNT(*) FROM order_db.outbox_message;" 2>$null
$types = docker exec mysql-rbac mysql -uroot -p123456 -N -e "SELECT GROUP_CONCAT(DISTINCT event_type) FROM order_db.outbox_message;" 2>$null
Check 'outbox events written' ([int]$outbox -ge 4) "count=$outbox types=$types"

Write-Host ''
Write-Host '=== 9. restore fixtures ==='
foreach ($f in @('10-user-schema.sql','11-user-data.sql','20-product-schema.sql','21-product-data.sql','30-wallet-schema.sql','31-wallet-data.sql','40-order-schema.sql','41-order-data.sql')) {
    Start-Process -FilePath 'docker' -ArgumentList @('exec','-i','mysql-rbac','mysql','-uroot','-p123456','--default-character-set=utf8mb4') -RedirectStandardInput "F:\Code\java-ee-course\final-microservices\sql\$f" -NoNewWindow -Wait | Out-Null
}
$r = Api $gw 'GET' '/api/wallet' (Login 'buyer1' '123456') $null
Check 'fixture restored (1200)' ($r.body.data.balance -eq 1200) "balance=$($r.body.data.balance)"

Write-Host ''
Write-Host ("RESULT: PASS={0} FAIL={1}" -f $pass, $fail)
if ($fail -gt 0) { exit 1 }
