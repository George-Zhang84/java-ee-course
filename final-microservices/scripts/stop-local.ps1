# stop-local.ps1 - stop campus-trade-cloud local JVMs started by start-local.ps1
# 优先按 logs\pids\*.pid 停止；PID 文件缺失时回落到端口，但只停命令行里带本项目 jar 的 java 进程
param(
    [string[]]$Services = @('auth', 'user', 'product', 'order', 'wallet', 'notify', 'file', 'gateway')
)

$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$piddir = Join-Path $root 'logs\pids'
$ports = @{ auth = 8101; user = 8102; product = 8103; order = 8104; wallet = 8106; notify = 8107; file = 8105; gateway = 8080 }

# 校验进程确实是本项目的服务，防止 PID 被系统复用后误杀
function Test-OwnJvm($procId, $svc) {
    $p = Get-CimInstance Win32_Process -Filter "ProcessId = $procId" -ErrorAction SilentlyContinue
    return ($p -and $p.Name -eq 'java.exe' -and $p.CommandLine -like "*$svc-1.0.0.jar*")
}

foreach ($s in $Services) {
    $candidates = @()
    $pidFile = Join-Path $piddir "$s.pid"
    if (Test-Path $pidFile) {
        $candidates += [int](Get-Content $pidFile -Raw).Trim()
    }
    else {
        $conn = Get-NetTCPConnection -LocalPort $ports[$s] -State Listen -ErrorAction SilentlyContinue
        if ($conn) { $candidates += ($conn | Select-Object -ExpandProperty OwningProcess -Unique) }
    }
    foreach ($procId in $candidates) {
        if (-not (Test-OwnJvm $procId $s)) {
            Write-Warning "$s : pid $procId is not this project's JVM, skipped"
            continue
        }
        try {
            Stop-Process -Id $procId -Force -ErrorAction Stop
            Write-Host "stopped $s pid $procId"
        }
        catch { Write-Warning "$s pid $procId : $($_.Exception.Message)" }
    }
    if (Test-Path $pidFile) { Remove-Item $pidFile -Force }
}
Write-Host 'done'
