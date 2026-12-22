# Local private instance, isolated from the original demonstration volumes.
param([switch]$InitializeAdmin, [switch]$WithTranslation)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
function Assert-Exit { if ($LASTEXITCODE -ne 0) { throw "Docker command failed (exit $LASTEXITCODE)." } }
function New-Secret {
    $bytes = New-Object byte[] 48
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    [Convert]::ToBase64String($bytes)
}
foreach ($key in @('JWT_SECRET','DB_USERNAME','DB_PASSWORD','MYSQL_ROOT_PASSWORD','ADMIN_BOOTSTRAP_ENABLED','ADMIN_BOOTSTRAP_EMAIL','ADMIN_BOOTSTRAP_BCRYPT','COMPOSE_FILE','COMPOSE_PROFILES','COOKIE_SECURE','ALLOWED_ORIGINS','APP_BASE_URL')) {
    if (Test-Path "Env:$key") { throw "Close this terminal or unset $key before starting the private instance." }
}
docker info --format '{{.ServerVersion}}'; Assert-Exit
if (-not (Test-Path .env.private)) {
    if (-not $InitializeAdmin) { throw 'First run: use .\START_WINDOWS.bat -InitializeAdmin.' }
    $existing = docker volume ls -q --filter 'name=stageflow-manar_mysql-data'; Assert-Exit
    if ($existing -contains 'stageflow-manar_mysql-data') { throw 'Existing database found without .env.private. Restore its original configuration; do not reset it.' }
    $cfg = Get-Content .env.example -Raw
    foreach ($key in @('JWT_SECRET','DB_PASSWORD','MYSQL_ROOT_PASSWORD')) {
        $cfg = $cfg -replace ('(?m)^' + $key + '=.*$'), ($key + '=' + (New-Secret))
    }
    $cfg = $cfg -replace '(?m)^DEMO_MODE=.*$', 'DEMO_MODE=false' -replace '(?m)^SWAGGER_PUBLIC=.*$', 'SWAGGER_PUBLIC=false'
    [IO.File]::WriteAllText((Join-Path $PWD '.env.private'),$cfg,(New-Object Text.UTF8Encoding($false)))
}
# Enroll before any private backend starts. A missing file never disables MFA.
$mfaDir = Join-Path $PWD '.secrets'
$mfaPath = Join-Path $mfaDir 'manar.mfa-secrets'
if (-not (Test-Path $mfaPath)) {
    $mfaDir = Join-Path $PWD '.secrets'
    New-Item -ItemType Directory -Path $mfaDir -Force | Out-Null
    $mfaHelper = (Resolve-Path 'scripts/enroll-private-mfa.py').Path
    docker run --rm -it --mount "type=bind,source=$mfaDir,target=/out" --mount "type=bind,source=$mfaHelper,target=/tool/enroll.py,readonly" python:3.12-slim python /tool/enroll.py; Assert-Exit
    if (-not (Test-Path $mfaPath)) { throw 'MFA enrollment not completed.' }
}
# Confirm backend UID can read the mounted secret, without displaying it.
docker run --rm --user 10001:10001 --mount "type=bind,source=$mfaPath,target=/run/mfa,readonly" python:3.12-slim python -c "from pathlib import Path; assert len(Path('/run/mfa').read_text().split()) == 2"; Assert-Exit
$compose = @('compose','-p','stageflow-manar','--env-file','.env.private','-f','docker-compose.yml','-f','docker-compose.private.yml')
if ($InitializeAdmin) {
    $tempDir = Join-Path $PWD ('.secrets/private-bootstrap-' + [Guid]::NewGuid().ToString('N'))
    New-Item -ItemType Directory -Path $tempDir -Force | Out-Null
    $helper = (Resolve-Path 'scripts/create-private-admin.py').Path
    $tempEnv = Join-Path $tempDir '.env.private.bootstrap'
    try {
        # The password is entered interactively in a disposable container; only its BCrypt hash is written.
        docker run --rm -it --mount "type=bind,source=$tempDir,target=/out" --mount "type=bind,source=$helper,target=/tool/create-private-admin.py,readonly" --mount "type=bind,source=$mfaDir,target=/mfa,readonly" python:3.12-slim sh -ec 'pip install --disable-pip-version-check --quiet bcrypt==4.3.0 && python /tool/create-private-admin.py'; Assert-Exit
        if (-not (Test-Path $tempEnv)) { throw 'Bootstrap file missing.' }
        $init = @('compose','-p','stageflow-manar','--env-file','.env.private','--env-file',$tempEnv,'-f','docker-compose.yml','-f','docker-compose.private.yml')
        & docker @init config --quiet; Assert-Exit
        & docker @init up -d --build --wait --wait-timeout 300; Assert-Exit
    } finally {
        # Remove the bootstrap-enabled container even on failure, preserve every volume.
        try { & docker @compose down; if ($LASTEXITCODE -ne 0) { Write-Warning 'Private container cleanup failed; stop it before proceeding.' } } finally {
            Remove-Item -LiteralPath $tempDir -Recurse -Force
        }
    }
    if ($LASTEXITCODE -ne 0) { throw 'Private bootstrap cleanup failed.' }
}
if ($WithTranslation) { $compose += @('-f','docker-compose.translation.yml') }
& docker @compose config --quiet; Assert-Exit
& docker @compose up -d --build --wait --wait-timeout 300; Assert-Exit
& docker @compose ps; Assert-Exit
Write-Host 'Local private StageFlow: http://localhost:8081 | Test mail: http://localhost:8025'
Write-Host 'Demo data disabled. Existing demo volumes preserved. Local mode only (not public production).'
