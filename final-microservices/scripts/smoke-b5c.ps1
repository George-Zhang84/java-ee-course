# smoke-b5c.ps1 - review + order timeout cancellation (B5c)
#   1) review only after COMPLETED, only participants, only once
#   2) credit score moves (+1 for >=4 stars, -2 for <=2 stars)
#   3) product reviews are public
#   4) unpaid order is auto cancelled after timeout, product back to ON_SALE
#   5) outbox records ORDER_TIMEOUT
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

Write-Host '=== 0. reset fixtures ==='
$files = @('10-user-schema.sql','11-user-data.sql','20-product-schema.sql','21-product-data.sql',
           '30-wallet-schema.sql','31-wallet-data.sql','40-order-schema.sql','41-order-data.sql',
           '50-notify-schema.sql','51-notify-data.sql')
foreach ($f in $files) {
    Start-Process -FilePath 'docker' -ArgumentList @('exec','-i','mysql-rbac','mysql','-uroot','-p123456','--default-character-set=utf8mb4') -RedirectStandardInput "F:\Code\java-ee-course\final-microservices\sql\$f" -NoNewWindow -Wait | Out-Null
}
Write-Host 'fixtures reset'

$buyer1 = Login 'buyer1' '123456'
$buyer2 = Login 'buyer2' '123456'
$seller1 = Login 'seller1' '123456'
$seller2 = Login 'seller2' '123456'
Check 'tokens issued' ($buyer1 -and $buyer2 -and $seller1 -and $seller2) 'ok'

Write-Host ''
Write-Host '=== 1. review rules ==='
# order 1: COMPLETED, buyer 3 (buyer1), seller 5 (seller1), product 5
$r = Api $gw 'POST' '/api/reviews' $buyer1 @{ orderId = 1; score = 5; content = 'very good seller' }
Check 'buyer review COMPLETED order -> 0' ($r.body.code -eq 0) "code=$($r.body.code) msg=$($r.body.message)"

$r = Api $gw 'POST' '/api/reviews' $buyer1 @{ orderId = 1; score = 4; content = 'again' }
Check 'duplicate review -> 2001' ($r.body.code -eq 2001) "code=$($r.body.code) msg=$($r.body.message)"

$r = Api $gw 'POST' '/api/reviews' $seller2 @{ orderId = 1; score = 5 }
Check 'non participant -> 2003' ($r.body.code -eq 2003) "code=$($r.body.code)"

# order 2: buyer 4 (buyer2) / seller 5, still UNPAID
$r = Api $gw 'POST' '/api/reviews' $buyer2 @{ orderId = 2; score = 5 }
Check 'unpaid order -> 2002' ($r.body.code -eq 2002) "code=$($r.body.code) msg=$($r.body.message)"

$r = Api $gw 'POST' '/api/reviews' $buyer1 @{ orderId = 1; score = 6 }
Check 'score out of range -> 1001' ($r.body.code -eq 1001) "code=$($r.body.code)"

Write-Host ''
Write-Host '=== 2. credit score ==='
$credit = (Sql "SELECT credit_score FROM user_db.sys_user WHERE id=5;").Trim()
Check 'seller credit 102 -> 103' ($credit -eq '103') "credit=$credit"

$r = Api $gw 'POST' '/api/reviews' $seller1 @{ orderId = 1; score = 2; content = 'late payment' }
Check 'seller reviews buyer (2 stars) -> 0' ($r.body.code -eq 0) "code=$($r.body.code)"
$credit = (Sql "SELECT credit_score FROM user_db.sys_user WHERE id=3;").Trim()
Check 'buyer credit 105 -> 103' ($credit -eq '103') "credit=$credit"

Write-Host ''
Write-Host '=== 3. review queries ==='
$r = Api $gw 'GET' '/api/products/5/reviews?page=1&size=10' $null $null
Check 'public product reviews' ($r.body.code -eq 0 -and $r.body.data.total -ge 1) "total=$($r.body.data.total)"
$row = $r.body.data.records | Select-Object -First 1
Check 'review row has nickname + score' ([bool]$row.reviewerNickname -and $row.score -ge 1) "nickname=$($row.reviewerNickname) score=$($row.score)"

$r = Api $gw 'GET' '/api/reviews/mine?page=1&size=10' $buyer1 $null
Check 'my reviews' ($r.body.code -eq 0 -and $r.body.data.total -eq 1) "total=$($r.body.data.total)"
$r = Api $gw 'GET' '/api/reviews/received?page=1&size=10' $seller1 $null
Check 'received reviews' ($r.body.code -eq 0 -and $r.body.data.total -eq 1) "total=$($r.body.data.total)"
$r = Api $gw 'GET' '/api/orders/1' $buyer1 $null
Check 'order detail reviewed=true' ($r.body.data.reviewed -eq $true) "reviewed=$($r.body.data.reviewed)"
$r = Api $gw 'GET' '/api/orders?role=buyer' $buyer1 $null
$order1 = $r.body.data.records | Where-Object { $_.id -eq 1 }
Check 'order list reviewed flag' ($order1.reviewed -eq $true) "reviewed=$($order1.reviewed)"

Write-Host ''
Write-Host '=== 4. timeout cancellation ==='
# order 2 was seeded 20 minutes ago and is still UNPAID; product 1 is LOCKED
Write-Host 'waiting up to 120s for the timeout task'
$cancelled = $false
for ($i = 0; $i -lt 24; $i++) {
    Start-Sleep -Seconds 5
    $st = (Sql "SELECT status FROM order_db.`order` WHERE id=2;").Trim()
    if ($st -eq 'CANCELLED') { $cancelled = $true; break }
}
Check 'overdue order auto cancelled' $cancelled "status=$st"
$r = Api $gw 'GET' '/api/orders/2' $buyer2 $null
$reason = $r.body.data.cancelReason
Check 'cancel reason recorded' ([bool]$reason) "reason=$reason"
$p1 = (Sql "SELECT status FROM product_db.product WHERE id=1;").Trim()
Check 'product 1 back to ON_SALE' ($p1 -eq 'ON_SALE') "status=$p1"
$evt = (Sql "SELECT COUNT(*) FROM order_db.outbox_message WHERE event_type='ORDER_TIMEOUT';").Trim()
Check 'outbox ORDER_TIMEOUT recorded' ([int]$evt -ge 1) "count=$evt"

Write-Host ''
Write-Host '=== 5. restore fixtures ==='
foreach ($f in $files) {
    Start-Process -FilePath 'docker' -ArgumentList @('exec','-i','mysql-rbac','mysql','-uroot','-p123456','--default-character-set=utf8mb4') -RedirectStandardInput "F:\Code\java-ee-course\final-microservices\sql\$f" -NoNewWindow -Wait | Out-Null
}
$credit = (Sql "SELECT credit_score FROM user_db.sys_user WHERE id=5;").Trim()
Check 'fixture restored (102)' ($credit -eq '102') "credit=$credit"

Write-Host ''
Write-Host ("RESULT: PASS={0} FAIL={1}" -f $pass, $fail)
if ($fail -gt 0) { exit 1 }
