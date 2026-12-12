# status.ps1 - show port / actuator health / nacos registration for each service
$ports = [ordered]@{ gateway = 8080; auth = 8101; user = 8102; product = 8103; order = 8104; wallet = 8106; notify = 8107; file = 8105 }

Write-Host '=== ports ==='
foreach ($k in $ports.Keys) {
    $conn = Get-NetTCPConnection -LocalPort $ports[$k] -State Listen -ErrorAction SilentlyContinue
    if ($conn) { "  {0,-8} {1}  LISTEN pid={2}" -f $k, $ports[$k], $conn[0].OwningProcess }
    else { "  {0,-8} {1}  DOWN" -f $k, $ports[$k] }
}

Write-Host ''
Write-Host '=== actuator health ==='
foreach ($k in $ports.Keys) {
    try {
        $r = Invoke-RestMethod "http://127.0.0.1:$($ports[$k])/actuator/health" -TimeoutSec 3
        "  {0,-8} {1}" -f $k, $r.status
    }
    catch { "  {0,-8} UNREACHABLE ({1})" -f $k, $_.Exception.Message }
}

Write-Host ''
Write-Host '=== nacos service list ==='
try {
    $list = Invoke-RestMethod 'http://127.0.0.1:8848/nacos/v1/ns/service/list?pageNo=1&pageSize=50' -TimeoutSec 5
    $list.doms
}
catch { "  nacos query failed: $($_.Exception.Message)" }
