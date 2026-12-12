# smoke-b5b.ps1 - bargain (offer) acceptance for B5b
#   1) validation: own product / bargain disabled / price >= list price / duplicate pending
#   2) reject + cancel + re-offer rules
#   3) seller accepts -> bargain order created, product LOCKED
#   4) duplicate accept -> 2002
#   5) pay bargain order -> balances move
#   6) min-price auto accept on another product
#   7) list sent / received
#   8) expired offer is swept by the scheduled task
$ErrorActionPreference = 'Continue'
$gw = 'http://127.0.0.1:8080'
$direct = 'http://127.0.0.1:8101'
$pass = 0
$fail = 0

function Check($name, $ok, $detail) {
    if ($ok) { $script:pass++; Write-Host ("[PASS] {0,-46} {1}" -f $name, $detail) -ForegroundColor Green }
    else { $script:fail++; Write-Host ("[FAIL] {0,-46} {1}" -f $name, $detail) -ForegroundColor Red }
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
Write-Host '=== 1. offer validation ==='
# product 2: seller 5 (seller1), price 200.00, min 170.00, bargain allowed, ON_SALE
$r = Api $gw 'POST' '/api/offers' $seller1 @{ productId = 2; offerPrice = 150 }
Check 'seller cannot offer own product -> 2001' ($r.body.code -eq 2001) "code=$($r.body.code) msg=$($r.body.message)"

$r = Api $gw 'POST' '/api/offers' $buyer1 @{ productId = 3; offerPrice = 10 }
Check 'bargain disabled -> 2001' ($r.body.code -eq 2001) "code=$($r.body.code) msg=$($r.body.message)"

$r = Api $gw 'POST' '/api/offers' $buyer1 @{ productId = 2; offerPrice = 200 }
Check 'price >= list price -> 2001' ($r.body.code -eq 2001) "code=$($r.body.code) msg=$($r.body.message)"

$r = Api $gw 'POST' '/api/offers' $buyer1 @{ productId = 2; offerPrice = 150; message = 'can you do 150?' }
$offerA = $r.body.data.offerId
Check 'buyer1 offer 150 -> PENDING' ($r.body.code -eq 0 -and $r.body.data.autoAccepted -eq $false) "offerId=$offerA msg=$($r.body.message)"

$r = Api $gw 'POST' '/api/offers' $buyer1 @{ productId = 2; offerPrice = 140 }
Check 'duplicate pending -> 2001' ($r.body.code -eq 2001) "code=$($r.body.code) msg=$($r.body.message)"

Write-Host ''
Write-Host '=== 2. reject / cancel ==='
$r = Api $gw 'POST' '/api/offers' $buyer2 @{ productId = 2; offerPrice = 130 }
$offerB = $r.body.data.offerId
Check 'buyer2 offer 130 -> PENDING' ($r.body.code -eq 0) "offerId=$offerB"

$r = Api $gw 'POST' "/api/offers/$offerB/accept" $buyer2 $null
Check 'buyer cannot accept -> 2003' ($r.body.code -eq 2003) "code=$($r.body.code)"

$r = Api $gw 'POST' "/api/offers/$offerB/reject" $seller1 $null
Check 'seller reject -> 0' ($r.body.code -eq 0) "code=$($r.body.code)"

$r = Api $gw 'POST' "/api/offers/$offerB/accept" $seller1 $null
Check 'accept rejected offer -> 2002' ($r.body.code -eq 2002) "code=$($r.body.code)"

$r = Api $gw 'POST' '/api/offers' $buyer2 @{ productId = 2; offerPrice = 120 }
$offerC = $r.body.data.offerId
$r = Api $gw 'POST' "/api/offers/$offerC/cancel" $buyer2 $null
Check 'buyer cancel own offer -> 0' ($r.body.code -eq 0) "code=$($r.body.code)"

$r = Api $gw 'GET' '/api/offers/received?page=1&size=10' $seller1 $null
Check 'seller received list' ($r.body.code -eq 0 -and $r.body.data.total -ge 2) "total=$($r.body.data.total)"
$statuses = ($r.body.data.records | ForEach-Object { $_.status }) -join ','
Check 'received statuses include REJECTED/CANCELLED' ($statuses -match 'REJECTED' -and $statuses -match 'CANCELLED') "statuses=$statuses"
$first = $r.body.data.records | Select-Object -First 1
Check 'received row has product snapshot' ([bool]$first.productTitle -and [bool]$first.buyerNickname) "title=$($first.productTitle) buyer=$($first.buyerNickname)"

Write-Host ''
Write-Host '=== 3. accept -> bargain order ==='
$r = Api $gw 'POST' "/api/offers/$offerA/accept" $seller1 $null
$orderId = $r.body.data
Check 'seller accept -> order created' ($r.body.code -eq 0 -and $orderId -gt 0) "orderId=$orderId code=$($r.body.code)"

$r = Api $gw 'GET' "/api/orders/$orderId" $buyer1 $null
Check 'order origin BARGAIN amount 150' ($r.body.data.origin -eq 'BARGAIN' -and $r.body.data.amount -eq 150 -and $r.body.data.offerId -eq $offerA) "origin=$($r.body.data.origin) amount=$($r.body.data.amount) offerId=$($r.body.data.offerId)"
Check 'order status UNPAID' ($r.body.data.status -eq 'UNPAID') "status=$($r.body.data.status)"

$r = Api $gw 'GET' '/api/products/2' $seller1 $null
Check 'product 2 LOCKED after accept' ($r.body.data.status -eq 'LOCKED') "status=$($r.body.data.status)"

$r = Api $gw 'POST' "/api/offers/$offerA/accept" $seller1 $null
Check 'duplicate accept -> 2002' ($r.body.code -eq 2002) "code=$($r.body.code)"

Write-Host ''
Write-Host '=== 4. pay bargain order ==='
$r = Api $gw 'POST' "/api/orders/$orderId/pay" $buyer1 $null
Check 'pay bargain order -> 0' ($r.body.code -eq 0) "code=$($r.body.code) msg=$($r.body.message)"
$r = Api $gw 'GET' '/api/wallet' $buyer1 $null
Check 'buyer 1200 -> 1050' ($r.body.data.balance -eq 1050) "balance=$($r.body.data.balance)"
$r = Api $gw 'GET' '/api/wallet' $seller1 $null
Check 'seller 240 -> 390' ($r.body.data.balance -eq 390) "balance=$($r.body.data.balance)"

Write-Host ''
Write-Host '=== 5. min-price auto accept ==='
# product 6: seller 6 (seller2), price 300.00, min 250.00, ON_SALE
$r = Api $gw 'POST' '/api/offers' $buyer2 @{ productId = 6; offerPrice = 260 }
Check 'offer >= min price auto accepted' ($r.body.code -eq 0 -and $r.body.data.autoAccepted -eq $true) "auto=$($r.body.data.autoAccepted) orderId=$($r.body.data.orderId)"
$autoOrder = $r.body.data.orderId
$r = Api $gw 'GET' "/api/orders/$autoOrder" $buyer2 $null
Check 'auto order amount 260 origin BARGAIN' ($r.body.data.amount -eq 260 -and $r.body.data.origin -eq 'BARGAIN') "amount=$($r.body.data.amount) origin=$($r.body.data.origin)"
$r = Api $gw 'GET' '/api/products/6' $seller2 $null
Check 'product 6 LOCKED after auto accept' ($r.body.data.status -eq 'LOCKED') "status=$($r.body.data.status)"

Write-Host ''
Write-Host '=== 6. sent list ==='
$r = Api $gw 'GET' '/api/offers/sent?page=1&size=10' $buyer1 $null
Check 'buyer1 sent list' ($r.body.code -eq 0 -and $r.body.data.total -ge 1) "total=$($r.body.data.total)"
$r = Api $gw 'GET' '/api/offers/sent?page=1&size=10' $seller1 $null
Check 'seller1 sent list is empty' ($r.body.data.total -eq 0) "total=$($r.body.data.total)"

Write-Host ''
Write-Host '=== 7. expired offer sweep ==='
# insert an already-expired PENDING offer for buyer2 on product 2 (locked now, but expiry only checks time)
docker exec mysql-rbac mysql -uroot -p123456 -N -e "INSERT INTO order_db.bargain_offer (product_id,buyer_id,seller_id,offer_price,message,status,expire_time,create_time) VALUES (2,4,5,110.00,'expired fixture','PENDING',DATE_SUB(NOW(), INTERVAL 1 HOUR),DATE_SUB(NOW(), INTERVAL 25 HOUR));" 2>$null | Out-Null
$expiredId = (Sql "SELECT id FROM order_db.bargain_offer WHERE message='expired fixture';").Trim()
Write-Host "waiting up to 90s for expire task to sweep offer $expiredId"
$swept = $false
for ($i = 0; $i -lt 18; $i++) {
    Start-Sleep -Seconds 5
    $st = (Sql "SELECT status FROM order_db.bargain_offer WHERE id=$expiredId;").Trim()
    if ($st -eq 'EXPIRED') { $swept = $true; break }
}
Check 'expired offer swept to EXPIRED' $swept "status=$st"

Write-Host ''
Write-Host '=== 8. restore fixtures ==='
foreach ($f in $files) {
    Start-Process -FilePath 'docker' -ArgumentList @('exec','-i','mysql-rbac','mysql','-uroot','-p123456','--default-character-set=utf8mb4') -RedirectStandardInput "F:\Code\java-ee-course\final-microservices\sql\$f" -NoNewWindow -Wait | Out-Null
}
$r = Api $gw 'GET' '/api/wallet' (Login 'buyer1' '123456') $null
Check 'fixture restored (1200)' ($r.body.data.balance -eq 1200) "balance=$($r.body.data.balance)"

Write-Host ''
Write-Host ("RESULT: PASS={0} FAIL={1}" -f $pass, $fail)
if ($fail -gt 0) { exit 1 }
