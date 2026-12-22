# Destructive: development stack ONLY. Never use on production data.
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
Get-Command docker -ErrorAction Stop | Out-Null
if (-not (Test-Path .env)) { throw 'No local .env found.' }
if (-not (Select-String -Path .env -Pattern '^DEMO_MODE=true\s*$' -Quiet)) { throw 'Refusing: DEMO_MODE=true required.' }
if ((Read-Host 'This deletes local StageFlow demo database AND uploads. Type RESET STAGEFLOW DEMO') -cne 'RESET STAGEFLOW DEMO') { throw 'Cancelled.' }
docker compose --env-file .env -f docker-compose.yml -p stageflow down --volumes
if ($LASTEXITCODE -ne 0) { throw 'Reset failed.' }
Write-Host 'Demo volumes removed. Run start-local.ps1 to reseed.'
