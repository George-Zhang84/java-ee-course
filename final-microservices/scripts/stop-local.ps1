# stop-local.ps1 - stop campus-trade-cloud local JVMs by listening port
$ports = @(8080, 8101, 8102, 8103, 8104, 8105, 8106, 8107)
foreach ($p in $ports) {
    $conn = Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue
    if ($conn) {
        foreach ($procId in ($conn | Select-Object -ExpandProperty OwningProcess -Unique)) {
            try {
                Stop-Process -Id $procId -Force -ErrorAction Stop
                Write-Host "stopped port $p pid $procId"
            }
            catch { Write-Warning "port $p pid $procId : $($_.Exception.Message)" }
        }
    }
}
Write-Host 'done'
