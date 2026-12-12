# smoke-b3b.ps1 - product domain acceptance (B3b)
#   1) public list only ON_SALE; categories
#   2) minPrice hidden from non-owner, visible to owner
#   3) PENDING product invisible to anonymous (404)
#   4) publish -> PENDING -> audit -> ON_SALE -> appears in public list
#   5) horizontal permission: edit others' product -> 1003
#   6) PENDING cannot be on-sale directly -> 2002
#   7) favorite idempotent
#   8) view count anti-flood
#   9) internal lock/unlock CAS with signature
$ErrorActionPreference = 'Continue'
$gw = 'http://127.0.0.1:8080'
$direct = 'http://127.0.0.1:8101'
$secret = 'dev-only-internal-sign-secret-please-change'
$pass = 0
$fail = 0

function Check($name, $ok, $detail) {
    if ($ok) { $script:pass++; Write-Host ("[PASS] {0,-44} {1}" -f $name, $detail) -ForegroundColor Green }
    else { $script:fail++; Write-Host ("[FAIL] {0,-44} {1}" -f $name, $detail) -ForegroundColor Red }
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
    $hash = $hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes($payload))
    $sig = ([BitConverter]::ToString($hash)).Replace('-', '').ToLower()
    return @{ userId = $userId; ts = $ts; nonce = $nonce; sig = $sig }
}

function SignedApi($method, $path, $userId) {
    $s = Sign $method $path $userId 'USER'
    $headers = @{
        'X-User-Id' = "$userId"; 'X-Username' = 'buyer1'; 'X-Roles' = 'USER'
        'X-Timestamp' = "$($s.ts)"; 'X-Nonce' = $s.nonce; 'X-Signature' = $s.sig
    }
    try {
        $r = Invoke-WebRequest "http://127.0.0.1:8103$path" -Method $method -Headers $headers -UseBasicParsing -TimeoutSec 15
        return @{ status = $r.StatusCode; body = ($r.Content | ConvertFrom-Json) }
    }
    catch {
        $b = $null
        try { $b = $_.ErrorDetails.Message | ConvertFrom-Json } catch {}
        return @{ status = $_.Exception.Response.StatusCode.value__; body = $b }
    }
}

Write-Host '=== 0. reset product fixture ==='
foreach ($f in @('20-product-schema.sql', '21-product-data.sql')) {
    Start-Process -FilePath 'docker' -ArgumentList @('exec','-i','mysql-rbac','mysql','-uroot','-p123456','--default-character-set=utf8mb4') -RedirectStandardInput "F:\Code\java-ee-course\final-microservices\sql\$f" -NoNewWindow -Wait | Out-Null
}
Write-Host 'product_db reset'

$buyer1 = Login 'buyer1' '123456'
$buyer2 = Login 'buyer2' '123456'
$seller1 = Login 'seller1' '123456'
$manager = Login 'manager' '123456'
Check 'tokens issued' ($buyer1 -and $buyer2 -and $seller1 -and $manager) 'ok'

Write-Host ''
Write-Host '=== 1. public list / categories ==='
$r = Api $gw 'GET' '/api/products' $null $null
Check 'public list = 3 ON_SALE' ($r.body.code -eq 0 -and $r.body.data.total -eq 3) "total=$($r.body.data.total)"
$r = Api $gw 'GET' '/api/categories' $null $null
Check 'categories = 6' ($r.body.code -eq 0 -and @($r.body.data).Count -eq 6) "count=$(@($r.body.data).Count)"

Write-Host ''
Write-Host '=== 2. minPrice visibility ==='
$r = Api $gw 'GET' '/api/products/2' $buyer1 $null
Check 'buyer sees no minPrice' ($r.body.code -eq 0 -and $null -eq $r.body.data.minPrice) "minPrice=$($r.body.data.minPrice)"
$r = Api $gw 'GET' '/api/products/2' $seller1 $null
Check 'owner sees minPrice' ($r.body.code -eq 0 -and $r.body.data.minPrice -eq 170) "minPrice=$($r.body.data.minPrice) owner=$($r.body.data.owner)"

Write-Host ''
Write-Host '=== 3. hidden states ==='
$r = Api $gw 'GET' '/api/products/4' $null $null
Check 'anonymous PENDING -> 1004' ($r.body.code -eq 1004) "http=$($r.status) code=$($r.body.code)"
$r = Api $gw 'GET' '/api/products/4' $manager $null
Check 'admin sees PENDING' ($r.body.code -eq 0) "code=$($r.body.code) status=$($r.body.data.status)"

Write-Host ''
Write-Host '=== 4. publish -> audit -> on sale ==='
$create = Api $gw 'POST' '/api/products' $buyer1 @{
    title = 'B3b 测试商品'; categoryId = 1; price = 66.00; minPrice = 50.00
    allowBargain = 1; conditionLevel = '95新'; location = '测试地点'
    description = '自动化测试创建'; images = @('/uploads/demo/mouse.jpg')
}
$newId = $create.body.data
Check 'publish -> PENDING' ($create.body.code -eq 0 -and $newId -gt 0) "id=$newId"
$r = Api $gw 'GET' "/api/products/$newId" $buyer1 $null
Check 'new product PENDING' ($r.body.data.status -eq 'PENDING') "status=$($r.body.data.status)"
$r = Api $gw 'PUT' "/api/products/$newId/status" $buyer1 @{ status = 'ON_SALE' }
Check 'PENDING cannot on-sale' ($r.body.code -eq 2002) "code=$($r.body.code) msg=$($r.body.message)"
$r = Api $gw 'POST' "/api/admin/products/$newId/audit" $manager @{ approved = $true }
Check 'audit approved' ($r.body.code -eq 0) "code=$($r.body.code)"
$r = Api $gw 'GET' '/api/products' $null $null
Check 'public list now 4' ($r.body.data.total -eq 4) "total=$($r.body.data.total)"

Write-Host ''
Write-Host '=== 5. horizontal permission ==='
$r = Api $gw 'PUT' '/api/products/2' $buyer1 @{ title = 'hack'; categoryId = 1; price = 1.00 }
Check 'edit others -> 1003' ($r.body.code -eq 1003) "http=$($r.status) code=$($r.body.code)"

Write-Host ''
Write-Host '=== 6. favorite idempotent ==='
Api $gw 'POST' '/api/favorites/2' $buyer1 $null | Out-Null
$r = Api $gw 'POST' '/api/favorites/2' $buyer1 $null
Check 'duplicate favorite ok' ($r.body.code -eq 0) "code=$($r.body.code)"
$r = Api $gw 'GET' '/api/favorites' $buyer1 $null
Check 'favorite list has 1' ($r.body.code -eq 0 -and @($r.body.data).Count -eq 1) "count=$(@($r.body.data).Count)"
$r = Api $gw 'DELETE' '/api/favorites/2' $buyer1 $null
Check 'unfavorite ok' ($r.body.code -eq 0) "code=$($r.body.code)"

Write-Host ''
Write-Host '=== 7. view count anti-flood ==='
$v1 = (Api $gw 'GET' '/api/products/6' $null $null).body.data.views
$v2 = (Api $gw 'GET' '/api/products/6' $null $null).body.data.views
Check 'anonymous double view counted once' ($v1 -eq $v2) "first=$v1 second=$v2"

Write-Host ''
Write-Host '=== 8. internal lock / unlock (CAS) ==='
$r = SignedApi 'POST' '/internal/products/3/lock' 3
Check 'lock ON_SALE -> true' ($r.body.data.success -eq $true) "success=$($r.body.data.success)"
$r = SignedApi 'POST' '/internal/products/3/lock' 3
Check 'lock again -> false' ($r.body.data.success -eq $false) "success=$($r.body.data.success)"
$r = SignedApi 'POST' '/internal/products/3/unlock' 3
Check 'unlock -> true' ($r.body.data.success -eq $true) "success=$($r.body.data.success)"
$r = SignedApi 'POST' '/internal/products/3/sold' 3
Check 'sold without lock -> false' ($r.body.data.success -eq $false) "success=$($r.body.data.success)"

Write-Host ''
Write-Host '=== 9. restore fixture ==='
foreach ($f in @('20-product-schema.sql', '21-product-data.sql')) {
    Start-Process -FilePath 'docker' -ArgumentList @('exec','-i','mysql-rbac','mysql','-uroot','-p123456','--default-character-set=utf8mb4') -RedirectStandardInput "F:\Code\java-ee-course\final-microservices\sql\$f" -NoNewWindow -Wait | Out-Null
}
$r = Api $gw 'GET' '/api/products' $null $null
Check 'fixture restored (3 ON_SALE)' ($r.body.data.total -eq 3) "total=$($r.body.data.total)"

Write-Host ''
Write-Host ("RESULT: PASS={0} FAIL={1}" -f $pass, $fail)
if ($fail -gt 0) { exit 1 }
