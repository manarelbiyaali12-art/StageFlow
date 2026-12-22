# StageFlow — local demo only. The real production stack is separate.
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
function Assert-Exit { if ($LASTEXITCODE -ne 0) { throw "Command failed with exit code $LASTEXITCODE" } }
function New-Secret {
  $bytes = New-Object byte[] 48
  $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
  try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
  [Convert]::ToBase64String($bytes)
}
Get-Command docker -ErrorAction Stop | Out-Null
docker info --format '{{.ServerVersion}}' ; Assert-Exit
if (-not (Test-Path .env)) {
  $config = Get-Content .env.example -Raw
  $config = $config -replace '(?m)^JWT_SECRET=.*$', ('JWT_SECRET=' + (New-Secret))
  $config = $config -replace '(?m)^DB_PASSWORD=.*$', ('DB_PASSWORD=' + (New-Secret))
  $config = $config -replace '(?m)^MYSQL_ROOT_PASSWORD=.*$', ('MYSQL_ROOT_PASSWORD=' + (New-Secret))
  [System.IO.File]::WriteAllText((Join-Path $PWD '.env'),$config,(New-Object System.Text.UTF8Encoding($false)))
  Write-Host 'Created local .env with random secrets. Never share it.'
}
docker compose config --quiet; Assert-Exit
docker compose up -d --build --wait --wait-timeout 300; Assert-Exit
Write-Host 'Local demo: http://localhost:8081  |  Local mail: http://localhost:8025'
Write-Host 'Existing volumes have NOT been deleted.'
