# Local isolated demo smoke check using ONLY Docker Desktop. Not a production or full E2E certification.
# Stop other StageFlow demo stacks first (fixed loopback ports). Never run against production.
param([switch]$WithAI)
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '../..')
Get-Command docker -ErrorAction Stop | Out-Null
& docker info --format '{{.ServerVersion}}'
if ($LASTEXITCODE -ne 0) { throw 'Docker Desktop is not running.' }
# Shell environment takes precedence over --env-file; prevent accidental reuse of real configuration.
$keys = 'JWT_SECRET','DB_USERNAME','DB_PASSWORD','MYSQL_ROOT_PASSWORD','COOKIE_SECURE','ALLOWED_ORIGINS','APP_BASE_URL','DEMO_MODE','SWAGGER_PUBLIC','MATCHING_MODE','CV_SCAN_REQUIRED','CV_SCAN_HOST','CV_SCAN_PORT','AI_ENGINE_TOKEN','AI_OCR_ENABLED','CLAMAV_IMAGE','COMPOSE_PROJECT_NAME','COMPOSE_FILE','COMPOSE_PROFILES'
foreach ($key in $keys) { if (Test-Path "Env:$key") { throw "Unset $key in this terminal before running the isolated demo." } }
function New-Secret {
    $bytes = New-Object byte[] 48
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    [Convert]::ToBase64String($bytes)
}
$project = 'sf-check-' + [Guid]::NewGuid().ToString('N').Substring(0,12)
$evidence = Join-Path (Get-Location).Path ('deliverables/validation/' + $project)
New-Item -ItemType Directory -Path $evidence | Out-Null
$temp = Join-Path (Get-Location).Path ('.env.verify.' + $project)
$cfg = Get-Content .env.example -Raw
foreach ($key in 'JWT_SECRET','DB_PASSWORD','MYSQL_ROOT_PASSWORD') {
    $cfg = $cfg -replace ('(?m)^' + $key + '=.*$'), ($key + '=' + (New-Secret))
}
if ($WithAI) { $cfg += "`nAI_ENGINE_TOKEN=$(New-Secret)`nAI_OCR_ENABLED=true`n" }
[IO.File]::WriteAllText($temp,$cfg,(New-Object Text.UTF8Encoding($false)))
$argsCompose = @('compose','-p',$project,'--env-file',$temp,'-f','docker-compose.yml')
if ($WithAI) { $argsCompose += @('-f','docker-compose.ai.yml') }
$exitCode = 1
function Invoke-DockerCheck([string]$Log, [string[]]$Command) {
    # Native stderr is expected during Docker builds. Preserve the real native exit code.
    $old = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        & docker @argsCompose @Command 2>&1 | Out-File -FilePath (Join-Path $evidence $Log) -Encoding utf8
        $result = $LASTEXITCODE
    } finally { $ErrorActionPreference = $old }
    if ($result -ne 0) { throw "Docker command failed ($result). See $Log." }
}
try {
    Invoke-DockerCheck 'config-check.log' @('config','--quiet')
    Write-Host 'Building isolated demo; output is saved in the evidence directory.'
    Invoke-DockerCheck 'build.log' @('build')
    Invoke-DockerCheck 'startup.log' @('up','-d','--wait','--wait-timeout','300')
    $home = Invoke-WebRequest -UseBasicParsing -Uri 'http://localhost:8081/' -TimeoutSec 15
    $api = Invoke-WebRequest -UseBasicParsing -Uri 'http://localhost:8081/api/v1/internships?size=1' -TimeoutSec 15
    if ($home.StatusCode -ne 200 -or $api.StatusCode -ne 200) { throw 'Unexpected HTTP status' }
    if (-not $home.Headers['Content-Security-Policy']) { throw 'Missing CSP header' }
    @{home=$home.StatusCode;publicApi=$api.StatusCode;csp=$true;aiOverlay=[bool]$WithAI;scope='isolated demo startup and public HTTP smoke only'} | ConvertTo-Json | Set-Content (Join-Path $evidence 'smoke.json')
    $exitCode = 0
} catch {
    $_.Exception.Message | Set-Content (Join-Path $evidence 'error.txt')
    Write-Warning $_.Exception.Message
} finally {
    try { Invoke-DockerCheck 'containers.log' @('ps','-a') } catch { Write-Warning $_.Exception.Message }
    try { Invoke-DockerCheck 'compose.log' @('logs','--no-color','--tail','200') } catch { Write-Warning $_.Exception.Message }
    # Unique, script-generated project name; delete only its disposable test volumes.
    try { Invoke-DockerCheck 'cleanup.log' @('down','-v','--remove-orphans') } catch { $exitCode=1; Write-Warning $_.Exception.Message }
    Remove-Item $temp -Force -ErrorAction SilentlyContinue
    Set-Content (Join-Path $evidence 'exit-code.txt') $exitCode
    Write-Host "Evidence directory: $evidence (review/redact before sharing)."
}
exit $exitCode
