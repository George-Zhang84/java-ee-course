# start-local.ps1 - start campus-trade-cloud services as local JVMs
# Usage: powershell -ExecutionPolicy Bypass -File scripts\start-local.ps1
#        powershell -ExecutionPolicy Bypass -File scripts\start-local.ps1 -Services auth,product
param(
    [string[]]$Services = @('auth', 'user', 'product', 'order', 'wallet', 'notify', 'file', 'gateway')
)

$ErrorActionPreference = 'Stop'
$env:JAVA_HOME = 'F:\Java\ms-21.0.12.1'
$root = 'F:\Code\java-ee-course\final-microservices'
$logdir = Join-Path $root 'logs'
New-Item -ItemType Directory -Force -Path $logdir | Out-Null

$ports = @{ auth = 8101; user = 8102; product = 8103; order = 8104; wallet = 8106; notify = 8107; file = 8105; gateway = 8080 }
# 内存预算：宿主 15.6G 且在跑 IDE/浏览器，8 个 JVM 必须压在 1.8G 以内
$heap = @{ auth = '192m'; user = '192m'; product = '192m'; order = '192m'; wallet = '192m'; notify = '192m'; file = '160m'; gateway = '256m' }
$direct = @{ auth = '32m'; user = '32m'; product = '48m'; order = '32m'; wallet = '32m'; notify = '32m'; file = '32m'; gateway = '128m' }

foreach ($s in $Services) {
    $jar = Join-Path $root "$s\target\$s-1.0.0.jar"
    if (-not (Test-Path $jar)) {
        Write-Warning "missing jar: $jar (run mvn package first)"
        continue
    }
    $busy = Get-NetTCPConnection -LocalPort $ports[$s] -State Listen -ErrorAction SilentlyContinue
    if ($busy) {
        Write-Warning "port $($ports[$s]) already in use, skip $s"
        continue
    }
    $jvmArgs = @(
        "-Xmx$($heap[$s])",
        '-Xss256k',
        '-XX:MaxMetaspaceSize=128m',
        '-XX:ReservedCodeCacheSize=64m',
        "-XX:MaxDirectMemorySize=$($direct[$s])",
        '-XX:+UseSerialGC',
        '-XX:TieredStopAtLevel=1',
        '-Dserver.tomcat.threads.max=20',
        '-Dserver.tomcat.threads.min-spare=2',
        '-Dspring.jmx.enabled=false',
        '-Duser.timezone=Asia/Shanghai',
        '-Dfile.encoding=UTF-8',
        '-jar', $jar
    )
    Start-Process -FilePath "$env:JAVA_HOME\bin\java.exe" -ArgumentList $jvmArgs -WindowStyle Hidden `
        -WorkingDirectory $root `
        -RedirectStandardOutput (Join-Path $logdir "$s.out.log") `
        -RedirectStandardError (Join-Path $logdir "$s.err.log")
    Write-Host "started $s on port $($ports[$s]) heap -Xmx$($heap[$s])"
}

Write-Host ''
Write-Host "logs: $logdir"
Write-Host 'wait 40s then run: scripts\status.ps1'
