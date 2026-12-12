# smoke-b8-revoke.ps1 - per-user token invalidation (valid-after cutoff in Redis)
#   1) admin disables account -> old token 401, re-enable + re-login ok
#   2) admin resets password  -> old token 401, login with new password ok
#   3) user changes password  -> token on the other "device" 401
#   4) role permissions saved -> holders' old tokens 401, re-login ok
#   JWT iat has second precision, so each case waits >1s between login and revocation.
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

function Me($token) { return (Api $gw 'GET' '/api/auth/me' $token $null).status }

function Sql($q) { return (docker exec mysql-rbac mysql -uroot -p123456 -N -e $q 2>$null) }

function ResetUsers {
    foreach ($f in @('10-user-schema.sql', '11-user-data.sql')) {
        Start-Process -FilePath 'docker' -ArgumentList @('exec','-i','mysql-rbac','mysql','-uroot','-p123456','--default-character-set=utf8mb4') -RedirectStandardInput "$PSScriptRoot\..\sql\$f" -NoNewWindow -Wait | Out-Null
    }
    docker exec redis-trade redis-cli --scan --pattern 'trade:auth:*' 2>$null | ForEach-Object {
        docker exec redis-trade redis-cli DEL $_ 2>$null | Out-Null
    }
}

Write-Host '=== 0. reset user fixtures ==='
ResetUsers
$admin = Login 'admin' '123456'
Check 'admin token issued' ($null -ne $admin) 'ok'

Write-Host ''
Write-Host '=== 1. admin disables account ==='
$old = Login 'buyer2' '123456'
Check 'buyer2 token works before' ((Me $old) -eq 200) 'me=200'
Start-Sleep -Milliseconds 1200
$r = Api $gw 'PUT' '/api/admin/users/4/status' $admin @{ status = 0 }
Check 'admin disable buyer2' ($r.body.code -eq 0) "code=$($r.body.code)"
$st = Me $old
Check 'old token rejected after disable' ($st -eq 401) "me=$st"
$r = Api $gw 'PUT' '/api/admin/users/4/status' $admin @{ status = 1 }
Check 'admin re-enable buyer2' ($r.body.code -eq 0) "code=$($r.body.code)"
$new = Login 'buyer2' '123456'
$st = Me $new
Check 'fresh login works after re-enable' ($st -eq 200) "me=$st"
$st = Me $old
Check 'old token stays dead after re-enable' ($st -eq 401) "me=$st"

Write-Host ''
Write-Host '=== 2. admin resets password ==='
$old = Login 'buyer1' '123456'
Start-Sleep -Milliseconds 1200
$r = Api $gw 'PUT' '/api/admin/users/3/reset-password' $admin $null
$newPwd = $r.body.data.password
Check 'admin reset buyer1 password' ($r.body.code -eq 0 -and $newPwd) "code=$($r.body.code)"
$st = Me $old
Check 'old token rejected after reset' ($st -eq 401) "me=$st"
$new = Login 'buyer1' $newPwd
$st = Me $new
Check 'login with new password works' ($st -eq 200) "me=$st"

Write-Host ''
Write-Host '=== 3. user changes own password ==='
$dev1 = Login 'seller2' '123456'
$dev2 = Login 'seller2' '123456'
Start-Sleep -Milliseconds 1200
$r = Api $gw 'PUT' '/api/auth/password' $dev1 @{ oldPassword = '123456'; newPassword = 'Abc123456' }
Check 'seller2 change password' ($r.body.code -eq 0) "code=$($r.body.code)"
$st = Me $dev1
Check 'current device token rejected' ($st -eq 401) "me=$st"
$st = Me $dev2
Check 'other device token rejected' ($st -eq 401) "me=$st"
$new = Login 'seller2' 'Abc123456'
$st = Me $new
Check 'login with changed password works' ($st -eq 200) "me=$st"

Write-Host ''
Write-Host '=== 4. role permissions saved ==='
$holder = Login 'seller1' '123456'
$outsider = Login 'manager' '123456'
Start-Sleep -Milliseconds 1200
$ids = @(Sql "SELECT permission_id FROM user_db.sys_role_permission WHERE role_id=4 ORDER BY permission_id;" | ForEach-Object { [long]$_.Trim() })
$r = Api $gw 'PUT' '/api/admin/roles/4/permissions' $admin @{ permissionIds = $ids }
Check 'admin saves SELLER permissions' ($r.body.code -eq 0) "code=$($r.body.code) count=$($ids.Count)"
$st = Me $holder
Check 'SELLER holder token rejected' ($st -eq 401) "me=$st"
$st = Me $outsider
Check 'non-holder token unaffected' ($st -eq 200) "me=$st"
$st = Me (Login 'seller1' '123456')
Check 'holder re-login works' ($st -eq 200) "me=$st"

Write-Host ''
Write-Host '=== 5. restore fixtures ==='
ResetUsers
$st = Me (Login 'buyer1' '123456')
Check 'fixtures restored (buyer1/123456)' ($st -eq 200) "me=$st"

Write-Host ''
Write-Host ("smoke-b8-revoke: {0} passed, {1} failed" -f $pass, $fail)
if ($fail -gt 0) { exit 1 }
