# smoke-b2b.ps1 - user service + interface-level permission acceptance (B2b)
#   1) admin can list users / roles / permissions / logs
#   2) buyer1 (no user:manage) -> 403/1003
#   3) manager (user:manage but no role:manage) -> roles 403
#   4) disable buyer2 -> login rejected; enable -> login ok
#   5) reset password returns one-time plaintext, works for login
#   6) audit log written by @Audit aspect; login log paginated
$ErrorActionPreference = 'Continue'
$direct = 'http://127.0.0.1:8101'
$gw = 'http://127.0.0.1:8080'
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

Write-Host '=== 0. reset fixture ==='
$resetSql = 'F:\Code\java-ee-course\final-microservices\sql\99-reset-demo-data.sql'
Start-Process -FilePath 'docker' -ArgumentList @('exec','-i','mysql-rbac','mysql','-uroot','-p123456','--default-character-set=utf8mb4') -RedirectStandardInput $resetSql -NoNewWindow -Wait | Out-Null
Write-Host 'fixture reset done'

$admin = Login 'admin' '123456'
$manager = Login 'manager' '123456'
$buyer1 = Login 'buyer1' '123456'
Check 'tokens issued' ($admin -and $manager -and $buyer1) "admin=$([bool]$admin) manager=$([bool]$manager) buyer1=$([bool]$buyer1)"

Write-Host ''
Write-Host '=== 1. admin lists users / roles / permissions ==='
$r = Api $gw 'GET' '/api/admin/users?page=1&size=10' $admin $null
Check 'user page' ($r.body.code -eq 0 -and $r.body.data.total -ge 6) "total=$($r.body.data.total) first=$($r.body.data.records[0].username)"
$r = Api $gw 'GET' '/api/admin/roles' $admin $null
Check 'role list = 4' ($r.body.code -eq 0 -and @($r.body.data).Count -eq 4) "count=$(@($r.body.data).Count)"
$r = Api $gw 'GET' '/api/admin/permissions' $admin $null
Check 'permission list = 31' ($r.body.code -eq 0 -and @($r.body.data).Count -eq 31) "count=$(@($r.body.data).Count)"
$superRole = @($r = Api $gw 'GET' '/api/admin/roles' $admin $null; $r.body.data | Where-Object { $_.code -eq 'SUPER_ADMIN' })[0]
Check 'SUPER_ADMIN has 31 perms' (@($superRole.permissionIds).Count -eq 31) "perms=$(@($superRole.permissionIds).Count)"

Write-Host ''
Write-Host '=== 2. interface-level permission ==='
$r = Api $gw 'GET' '/api/admin/users' $buyer1 $null
Check 'buyer1 -> 403/1003' ($r.status -eq 403 -and $r.body.code -eq 1003) "http=$($r.status) code=$($r.body.code)"
$r = Api $gw 'GET' '/api/admin/users' $manager $null
Check 'manager -> 200' ($r.body.code -eq 0) "code=$($r.body.code)"
$r = Api $gw 'GET' '/api/admin/roles' $manager $null
Check 'manager roles -> 403' ($r.status -eq 403 -and $r.body.code -eq 1003) "http=$($r.status) code=$($r.body.code)"
$r = Api $gw 'GET' '/api/admin/roles' $null $null
Check 'anonymous -> 401' ($r.status -eq 401) "http=$($r.status)"

Write-Host ''
Write-Host '=== 3. disable / enable user ==='
$r = Api $gw 'PUT' '/api/admin/users/4/status' $admin @{ status = 0 }
Check 'disable buyer2' ($r.body.code -eq 0) "msg=$($r.body.message)"
$r = Api $direct 'POST' '/api/auth/login' $null @{ username = 'buyer2'; password = '123456' }
Check 'disabled cannot login' ($r.body.code -eq 1003) "code=$($r.body.code) msg=$($r.body.message)"
$r = Api $gw 'PUT' '/api/admin/users/4/status' $admin @{ status = 1 }
Check 'enable buyer2' ($r.body.code -eq 0) "msg=$($r.body.message)"
$r = Api $direct 'POST' '/api/auth/login' $null @{ username = 'buyer2'; password = '123456' }
Check 'enabled can login' ($r.body.code -eq 0) "code=$($r.body.code)"
Check 'cannot disable self' ((Api $gw 'PUT' '/api/admin/users/1/status' $admin @{ status = 0 }).body.code -eq 2001) "guard works"

Write-Host ''
Write-Host '=== 4. reset password ==='
$r = Api $gw 'PUT' '/api/admin/users/4/reset-password' $admin $null
$newPwd = $r.body.data.password
Check 'reset returns plaintext' ($r.body.code -eq 0 -and $newPwd.Length -eq 10) "len=$($newPwd.Length)"
$r = Api $direct 'POST' '/api/auth/login' $null @{ username = 'buyer2'; password = $newPwd }
Check 'login with new password' ($r.body.code -eq 0) "code=$($r.body.code)"

Write-Host ''
Write-Host '=== 5. audit / login logs ==='
$r = Api $gw 'GET' '/api/admin/audit-logs?page=1&size=20' $admin $null
Check 'audit log written' ($r.body.code -eq 0 -and $r.body.data.total -ge 3) "total=$($r.body.data.total)"
$r = Api $gw 'GET' '/api/admin/login-logs?page=1&size=20' $admin $null
Check 'login log paginated' ($r.body.code -eq 0 -and $r.body.data.total -ge 4) "total=$($r.body.data.total)"
$r = Api $gw 'GET' '/api/admin/login-logs?username=buyer1' $admin $null
Check 'login log filtered' ($r.body.code -eq 0 -and $r.body.data.total -ge 1) "total=$($r.body.data.total)"

Write-Host ''
Write-Host '=== 6. role permission matrix update ==='
$r = Api $gw 'PUT' '/api/admin/roles/3/permissions' $admin @{ permissionIds = @(1,2,3,13) }
Check 'update role perms' ($r.body.code -eq 0) "msg=$($r.body.message)"
$r = Api $gw 'GET' '/api/admin/roles' $admin $null
$userRole = @($r.body.data | Where-Object { $_.code -eq 'USER' })[0]
Check 'matrix persisted (4)' (@($userRole.permissionIds).Count -eq 4) "count=$(@($userRole.permissionIds).Count)"

Write-Host ''
Write-Host '=== restore fixture ==='
# 角色权限矩阵被改过，直接重放初始化数据会主键冲突；用 schema + data 完整重建（测试库，可接受）
foreach ($f in @('10-user-schema.sql', '11-user-data.sql')) {
    Start-Process -FilePath 'docker' `
        -ArgumentList @('exec','-i','mysql-rbac','mysql','-uroot','-p123456','--default-character-set=utf8mb4') `
        -RedirectStandardInput "F:\Code\java-ee-course\final-microservices\sql\$f" -NoNewWindow -Wait | Out-Null
}
$r2 = Api $gw 'GET' '/api/admin/roles' $admin $null
$restored = @($r2.body.data | Where-Object { $_.code -eq 'USER' })[0]
Check 'fixture restored (USER 20 perms)' (@($restored.permissionIds).Count -eq 20) "count=$(@($restored.permissionIds).Count)"

Write-Host ''
Write-Host ("RESULT: PASS={0} FAIL={1}" -f $pass, $fail)
if ($fail -gt 0) { exit 1 }
