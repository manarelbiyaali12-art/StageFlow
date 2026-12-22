$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
Get-Command docker -ErrorAction Stop | Out-Null
docker compose stop
if ($LASTEXITCODE -ne 0) { throw "Docker Compose stop failed" }
Write-Host 'StageFlow stopped. Data volumes retained.'
