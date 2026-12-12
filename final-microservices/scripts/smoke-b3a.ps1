# smoke-b3a.ps1 - file service acceptance (B3a)
#   1) upload real png -> url; static access returns image
#   2) anonymous upload -> 401
#   3) disguised script (renamed to .png) -> 5001 (magic byte check)
#   4) oversize file -> 5001
#   5) delete -> 0, then 404
#   6) path traversal delete -> 1001
#   7) response carries traceId
$ErrorActionPreference = 'Continue'
$gw = 'http://127.0.0.1:8080'
$pass = 0
$fail = 0

function Check($name, $ok, $detail) {
    if ($ok) { $script:pass++; Write-Host ("[PASS] {0,-40} {1}" -f $name, $detail) -ForegroundColor Green }
    else { $script:fail++; Write-Host ("[FAIL] {0,-40} {1}" -f $name, $detail) -ForegroundColor Red }
}

function ReadJson($path) {
    if (Test-Path $path) { return (Get-Content $path -Encoding UTF8 -Raw | ConvertFrom-Json) }
    return $null
}

# 准备文件
$png = [Convert]::FromBase64String('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==')
$pngPath = Join-Path $env:TEMP 'b3a-ok.png'
[IO.File]::WriteAllBytes($pngPath, $png)

$evilPath = Join-Path $env:TEMP 'b3a-evil.ps1'
Set-Content -Path $evilPath -Value 'Write-Host hacked' -Encoding UTF8

$bigPath = Join-Path $env:TEMP 'b3a-big.png'
$bigBytes = New-Object byte[] (6 * 1024 * 1024)
[Array]::Copy($png, $bigBytes, $png.Length)
[IO.File]::WriteAllBytes($bigPath, $bigBytes)

Write-Host '=== 0. login ==='
curl.exe -s -o "$env:TEMP\b3a-login.json" -X POST http://127.0.0.1:8101/api/auth/login -H "Content-Type: application/json" -d '{\"username\":\"buyer1\",\"password\":\"123456\"}' | Out-Null
$token = (ReadJson "$env:TEMP\b3a-login.json").data.token
Check 'token issued' ($null -ne $token) "len=$($token.Length)"

Write-Host ''
Write-Host '=== 1. upload real image ==='
curl.exe -s -o "$env:TEMP\b3a-up.json" -X POST "$gw/api/upload/image" -H "Authorization: Bearer $token" -F "file=@$pngPath" | Out-Null
$up = ReadJson "$env:TEMP\b3a-up.json"
$url = $up.data.url
Check 'upload ok' ($up.code -eq 0 -and $url -like '/uploads/*') "url=$url"
Check 'traceId present' ($null -ne $up.traceId -and $up.traceId.Length -eq 16) "traceId=$($up.traceId)"

Write-Host ''
Write-Host '=== 2. static access ==='
$resp = Invoke-WebRequest "$gw$url" -UseBasicParsing
Check 'static 200 image/png' ($resp.StatusCode -eq 200 -and $resp.Headers['Content-Type'] -like 'image/png*') "status=$($resp.StatusCode) type=$($resp.Headers['Content-Type'])"

Write-Host ''
Write-Host '=== 3. anonymous upload rejected ==='
$code = curl.exe -s -o NUL -w "%{http_code}" -X POST "$gw/api/upload/image" -F "file=@$pngPath"
Check 'anonymous -> 401' ($code -eq '401') "http=$code"

Write-Host ''
Write-Host '=== 4. disguised script rejected ==='
curl.exe -s -o "$env:TEMP\b3a-evil.json" -X POST "$gw/api/upload/image" -H "Authorization: Bearer $token" -F "file=@$evilPath;filename=evil.png;type=image/png" | Out-Null
$evil = ReadJson "$env:TEMP\b3a-evil.json"
Check 'fake png -> 5001' ($evil.code -eq 5001) "code=$($evil.code) msg=$($evil.message)"

Write-Host ''
Write-Host '=== 5. oversize rejected ==='
curl.exe -s -o "$env:TEMP\b3a-big.json" -X POST "$gw/api/upload/image" -H "Authorization: Bearer $token" -F "file=@$bigPath" | Out-Null
$big = ReadJson "$env:TEMP\b3a-big.json"
Check '6MB -> 5001' ($big.code -eq 5001) "code=$($big.code) msg=$($big.message)"

Write-Host ''
Write-Host '=== 6. delete ==='
curl.exe -s -o "$env:TEMP\b3a-del.json" -X DELETE "$gw/api/upload/image?url=$url" -H "Authorization: Bearer $token" | Out-Null
$del = ReadJson "$env:TEMP\b3a-del.json"
Check 'delete ok' ($del.code -eq 0) "code=$($del.code)"
$code = curl.exe -s -o NUL -w "%{http_code}" "$gw$url"
Check 'after delete -> 404' ($code -eq '404') "http=$code"

Write-Host ''
Write-Host '=== 7. path traversal ==='
curl.exe -s -o "$env:TEMP\b3a-trav.json" -X DELETE "$gw/api/upload/image?url=/uploads/../../Windows/win.ini" -H "Authorization: Bearer $token" | Out-Null
$trav = ReadJson "$env:TEMP\b3a-trav.json"
Check 'traversal -> 1001' ($trav.code -eq 1001) "code=$($trav.code) msg=$($trav.message)"

Write-Host ''
Write-Host ("RESULT: PASS={0} FAIL={1}" -f $pass, $fail)
if ($fail -gt 0) { exit 1 }
