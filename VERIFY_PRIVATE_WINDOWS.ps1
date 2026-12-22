# Read-only checks against the already running private instance; no data reset.
param([switch]$Browser)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$base = 'http://localhost:8081'
$evidence = Join-Path $PWD ('deliverables/validation/private-local-' + (Get-Date -Format yyyyMMdd-HHmmss))
New-Item -ItemType Directory -Path $evidence | Out-Null
$meta = Invoke-RestMethod "$base/api/v1/meta"
if ($meta.demoMode -ne $false) { throw 'Wrong stack: private mode not confirmed.' }
$meta | ConvertTo-Json | Set-Content (Join-Path $evidence 'meta.json')
$home = Invoke-WebRequest "$base/" -UseBasicParsing
if ($home.StatusCode -ne 200) { throw 'Home page not available.' }
foreach ($path in @('/api/v1/admin/dashboard','/api/v1/recruiter/dashboard','/api/v1/me/dashboard')) {
    $status = 0
    try { $r = Invoke-WebRequest "$base$path" -UseBasicParsing; $status = [int]$r.StatusCode }
    catch { if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode } else { throw } }
    "$path : $status" | Add-Content (Join-Path $evidence 'anonymous-access.txt')
    if ($status -notin @(401,403)) { throw "Unexpected access result $status for $path" }
}
Write-Host "Private HTTP smoke checks PASS. Evidence: $evidence"
if ($Browser) {
    if (-not (Get-Command npm.cmd -ErrorAction SilentlyContinue)) { throw 'Node/npm required for browser tests.' }
    Push-Location e2e
    try {
        & npm.cmd ci; if ($LASTEXITCODE -ne 0) { throw 'npm ci failed' }
        & npx.cmd playwright install chromium; if ($LASTEXITCODE -ne 0) { throw 'Chromium installation failed' }
        $env:E2E_BASE_URL=$base; $env:SF_PRIVATE_E2E='1'
        & npx.cmd playwright test private-local-multilingual.spec.ts --workers=1; if ($LASTEXITCODE -ne 0) { throw 'Browser checks failed' }
    } finally { Remove-Item Env:SF_PRIVATE_E2E -ErrorAction SilentlyContinue; Remove-Item Env:E2E_BASE_URL -ErrorAction SilentlyContinue; Pop-Location }
}
