# package-source.ps1 - 打包源码交付物
#   产出：<repo>\20240648张豪杰-期末-校园二手商品交易微服务平台.zip
#   排除：构建产物、依赖、运行日志、上传文件、报告与视频素材、目录联接（node_modules junction）
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$stage = Join-Path $env:TEMP ('trade-zip-' + [guid]::NewGuid().ToString('N').Substring(0, 8))
$dest = Join-Path $stage 'final-microservices'
$zip = Join-Path (Split-Path $root -Parent) '20240648张豪杰-期末-校园二手商品交易微服务平台.zip'

Write-Host "staging -> $stage"
New-Item -ItemType Directory -Force -Path $dest | Out-Null

# /XJ 排除 junction（frontend/node_modules 是指向实验四的目录联接，顺着走会把整个依赖树打进去）
# /XD 逐个传目录名，不能拼成一个字符串
$roboArgs = @(
    $root, $dest, '/E', '/NFL', '/NDL', '/NJH', '/NJS', '/nc', '/ns', '/np', '/XJ',
    '/XD', 'target', 'node_modules', 'dist', '.git', 'logs', 'uploads', 'uploads.owners', 'report', '.idea',
    '/XF', '*.docx', '*.mp4', '*.pdf', '*.log', '*.tmp'
)
& robocopy @roboArgs | Out-Null
if ($LASTEXITCODE -ge 8) { throw "robocopy failed with code $LASTEXITCODE" }

# 补回 docs 下的交接文档（report 目录整体排除，但 00/01 要留）
$docDst = Join-Path $dest 'docs'
New-Item -ItemType Directory -Force -Path $docDst | Out-Null
Get-ChildItem (Join-Path $root 'docs') -File -Filter '*.md' | ForEach-Object {
    Copy-Item $_.FullName $docDst -Force
}

# 示意图的 mermaid 源码一并交付（报告里所有图都能用 mermaid 重新生成）
$mmdSrc = Join-Path $root 'docs\report\mermaid'
if (Test-Path $mmdSrc) {
    $mmdDst = Join-Path $dest 'docs\mermaid'
    New-Item -ItemType Directory -Force -Path $mmdDst | Out-Null
    Copy-Item (Join-Path $mmdSrc '*.mmd') $mmdDst -Force
}

if (-not (Test-Path (Join-Path $dest 'deploy'))) { throw 'deploy/ missing from package' }
if (-not (Test-Path (Join-Path $dest 'pom.xml'))) { throw 'pom.xml missing from package' }

if (Test-Path $zip) { Remove-Item $zip -Force }
Compress-Archive -Path $dest -DestinationPath $zip -CompressionLevel Optimal
Remove-Item $stage -Recurse -Force

Add-Type -AssemblyName System.IO.Compression.FileSystem
$z = [IO.Compression.ZipFile]::OpenRead($zip)
$count = $z.Entries.Count
$names = $z.Entries | ForEach-Object { $_.FullName }
$z.Dispose()
$item = Get-Item $zip
Write-Host ("zip: {0}" -f $zip)
Write-Host ("size: {0:n1} MB, entries: {1}" -f ($item.Length / 1MB), $count)
Write-Host '--- sanity checks ---'
foreach ($k in @('final-microservices\pom.xml', 'final-microservices\order\pom.xml', 'final-microservices\frontend\package.json', 'final-microservices\sql\50-notify-schema.sql', 'final-microservices\deploy\docker-compose.yml', 'final-microservices\README.md', 'final-microservices\docs\01-进度与交接.md')) {
    $hit = $names -contains $k
    Write-Host ("{0} {1}" -f ($(if ($hit) { '[OK]  ' } else { '[MISS]' })), $k)
}
$bad = $names | Where-Object { $_ -match 'node_modules|/target/|/logs/|/report/|uploads\.owners' }
Write-Host ("forbidden entries: {0}" -f @($bad).Count)
