# smoke-b2a.ps1 - authentication acceptance tests (B2a)
#
# 说明：网关对 /api/auth/** 限流 5 QPS（演示用），脚本要跑几十次登录，
#       若全部走网关会被 1005 拦掉，测不出真正的业务逻辑。
#       因此：业务用例直连 auth:8101（不经限流），
#             需要网关注入身份的用例（/me、改密）走 8080，
#             并在两组之间加少量间隔，避免触发 5 QPS。
$ErrorActionPreference = 'Continue'
$direct = 'http://127.0.0.1:8101'
$gw = 'http://127.0.0.1:8080'
$pass = 0
$fail = 0

function Check($name, $ok, $detail) {
    if ($ok) { $script:pass++; Write-Host ("[PASS] {0,-42} {1}" -f $name, $detail) -ForegroundColor Green }
    else { $script:fail++; Write-Host ("[FAIL] {0,-42} {1}" -f $name, $detail) -ForegroundColor Red }
}

function Api($base, $method, $path, $token, $bodyObj) {
    $headers = @{}
    if ($token) { $headers['Authorization'] = "Bearer $token" }
    $params = @{
        Uri = "$base$path"; Method = $method; Headers = $headers
        UseBasicParsing = $true; TimeoutSec = 15
    }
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

Write-Host '=== 0. reset fixture (idempotent) ==='
# 上一轮用例若中途失败（例如改密后未能改回），会污染下一轮；这里先复位演示数据。
# 用 SQL 文件而不是 mysql -e：命令行里的 '$2a$...' 会被 PowerShell 展开成空串，把密码写坏。
$resetSql = 'F:\Code\java-ee-course\final-microservices\sql\99-reset-demo-data.sql'
Start-Process -FilePath 'docker' `
    -ArgumentList @('exec','-i','mysql-rbac','mysql','-uroot','-p123456','--default-character-set=utf8mb4') `
    -RedirectStandardInput $resetSql -NoNewWindow -Wait | Out-Null
docker exec redis-trade redis-cli KEYS 'trade:auth:fail:*' 2>$null | ForEach-Object { if ($_) { docker exec redis-trade redis-cli DEL $_ 2>$null | Out-Null } }
Write-Host 'fixture reset done'

Write-Host ''
Write-Host '=== 1. six demo accounts (direct auth:8101) ==='
$tokens = @{}
$expected = @(
    @{ u = 'admin';   roles = @('SUPER_ADMIN'); perms = 31 },
    @{ u = 'manager'; roles = @('ADMIN');       perms = 12 },
    @{ u = 'buyer1';  roles = @('USER');        perms = 20 },
    @{ u = 'buyer2';  roles = @('USER');        perms = 20 },
    @{ u = 'seller1'; roles = @('USER', 'SELLER'); perms = 20 },
    @{ u = 'seller2'; roles = @('USER', 'SELLER'); perms = 20 }
)
foreach ($e in $expected) {
    $r = Api $direct 'POST' '/api/auth/login' $null @{ username = $e.u; password = '123456' }
    $ok = $r.status -eq 200 -and $r.body.code -eq 0
    if ($ok) { $tokens[$e.u] = $r.body.data.token }
    $roles = if ($ok) { @($r.body.data.roles) } else { @() }
    $permCount = if ($ok) { @($r.body.data.permissions).Count } else { -1 }
    $roleOk = $false
    if ($roles.Count -gt 0) {
        $roleOk = (Compare-Object ($roles | Sort-Object) ($e.roles | Sort-Object)).Count -eq 0
    }
    Check "login:$($e.u)" ($ok -and $roleOk -and $permCount -eq $e.perms) "roles=$($roles -join ',') perms=$permCount"
}

Write-Host ''
Write-Host '=== 2. credential errors are indistinguishable ==='
$r1 = Api $direct 'POST' '/api/auth/login' $null @{ username = 'buyer1'; password = 'wrongpass' }
$r2 = Api $direct 'POST' '/api/auth/login' $null @{ username = 'nobody_xyz'; password = 'wrongpass' }
Check 'wrong password -> 1002' ($r1.body.code -eq 1002) "code=$($r1.body.code) msg=$($r1.body.message)"
Check 'unknown user -> 1002' ($r2.body.code -eq 1002) "code=$($r2.body.code)"
Check 'identical message' ($r1.body.message -eq $r2.body.message) "$($r1.body.message)"

Write-Host ''
Write-Host '=== 3. five failures lock the account ==='
docker exec redis-trade redis-cli DEL trade:auth:fail:buyer2 2>$null | Out-Null
for ($i = 1; $i -le 5; $i++) { Api $direct 'POST' '/api/auth/login' $null @{ username = 'buyer2'; password = 'badpass' } | Out-Null }
$r = Api $direct 'POST' '/api/auth/login' $null @{ username = 'buyer2'; password = '123456' }
Check '6th attempt -> 1005' ($r.body.code -eq 1005) "code=$($r.body.code) msg=$($r.body.message)"
docker exec redis-trade redis-cli DEL trade:auth:fail:buyer2 2>$null | Out-Null
$r = Api $direct 'POST' '/api/auth/login' $null @{ username = 'buyer2'; password = '123456' }
Check 'after reset -> login ok' ($r.body.code -eq 0) "code=$($r.body.code)"

Write-Host ''
Write-Host '=== 4. /me via gateway (identity injection) ==='
Start-Sleep -Milliseconds 400
$r = Api $gw 'GET' '/api/auth/me' $tokens['buyer1'] $null
Check 'me returns profile' ($r.body.code -eq 0 -and $r.body.data.username -eq 'buyer1' -and @($r.body.data.permissions).Count -eq 20) "nickname=$($r.body.data.nickname) balance=$($r.body.data.balance)"

Write-Host ''
Write-Host '=== 5. logout revokes token immediately ==='
Start-Sleep -Milliseconds 400
$r = Api $direct 'POST' '/api/auth/logout' $tokens['buyer2'] $null
Check 'logout ok' ($r.body.code -eq 0) "code=$($r.body.code)"
Start-Sleep -Milliseconds 400
$r = Api $gw 'GET' '/api/auth/me' $tokens['buyer2'] $null
Check 'revoked token -> 401' ($r.status -eq 401) "http=$($r.status) code=$($r.body.code)"

Write-Host ''
Write-Host '=== 6. change password (via gateway, needs identity) ==='
Start-Sleep -Milliseconds 400
$r = Api $direct 'POST' '/api/auth/login' $null @{ username = 'buyer2'; password = '123456' }
$t2 = $r.body.data.token
Start-Sleep -Milliseconds 400
$r = Api $gw 'PUT' '/api/auth/password' $t2 @{ oldPassword = '123456'; newPassword = '12345678' }
Check 'change password ok' ($r.body.code -eq 0) "code=$($r.body.code) msg=$($r.body.message)"
Start-Sleep -Milliseconds 400
$r = Api $gw 'GET' '/api/auth/me' $t2 $null
Check 'old token revoked' ($r.status -eq 401) "http=$($r.status)"
$r = Api $direct 'POST' '/api/auth/login' $null @{ username = 'buyer2'; password = '12345678' }
Check 'new password works' ($r.body.code -eq 0) "code=$($r.body.code)"
$t3 = $r.body.data.token
Start-Sleep -Milliseconds 400
$r = Api $gw 'PUT' '/api/auth/password' $t3 @{ oldPassword = '12345678'; newPassword = '123456' }
Check 'restore password ok' ($r.body.code -eq 0) "code=$($r.body.code)"

Write-Host ''
Write-Host '=== 7. register ==='
$newUser = 'flow' + (Get-Random -Maximum 9999)
$r = Api $direct 'POST' '/api/auth/register' $null @{ username = $newUser; password = '123456'; nickname = '测试用户' }
$regOk = $r.body.code -eq 0
Check 'register ok' $regOk "user=$newUser"
if ($regOk) {
    Check 'register grants USER only' ((@($r.body.data.roles) -join ',') -eq 'USER') "roles=$(@($r.body.data.roles) -join ',')"
    Check 'register perms = 20' (@($r.body.data.permissions).Count -eq 20) "perms=$(@($r.body.data.permissions).Count)"
    $script:newUser = $newUser
}
$r = Api $direct 'POST' '/api/auth/register' $null @{ username = $newUser; password = '123456'; nickname = '重复' }
Check 'duplicate username rejected' ($r.body.code -eq 2001) "code=$($r.body.code) msg=$($r.body.message)"

Write-Host ''
Write-Host '=== 8. input validation ==='
$r = Api $direct 'POST' '/api/auth/login' $null @{ username = ''; password = '123456' }
Check 'blank username -> 1001' ($r.body.code -eq 1001) "code=$($r.body.code) msg=$($r.body.message)"
$r = Api $direct 'POST' '/api/auth/login' $null @{ username = 'buyer1'; password = '123' }
Check 'short password -> 1001' ($r.body.code -eq 1001) "code=$($r.body.code)"

Write-Host ''
Write-Host ("RESULT: PASS={0} FAIL={1}" -f $pass, $fail)
if ($fail -gt 0) { exit 1 }
