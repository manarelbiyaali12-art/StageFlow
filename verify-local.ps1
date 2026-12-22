# Execute from Windows PowerShell. Requires Java 25, Maven, Node 24, Docker Desktop and internet for dependencies.
# Run on a development PC, never on a production database. Stop other local StageFlow stacks first (ports may conflict).
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
function Check { if ($LASTEXITCODE -ne 0) { throw "Validation failed: exit $LASTEXITCODE" } }
Get-Command java,mvn,npm,npx,docker -ErrorAction Stop | Out-Null
java -version; Check
node -v; Check
docker info --format '{{.ServerVersion}}'; Check
Push-Location backend
try { mvn clean verify; Check } finally { Pop-Location }
Push-Location frontend
try { npm ci; Check; npx tsc --noEmit -p tsconfig.app.json; Check; npx ng test --watch=false --coverage; Check; npm run build; Check } finally { Pop-Location }
Push-Location e2e
try { npm ci; Check; npx playwright install chromium; Check } finally { Pop-Location }
# Isolated ephemeral test project and a random temporary JWT secret. Never run down -v on the normal project.
$project = 'sf-verify-' + ([Guid]::NewGuid().ToString('N').Substring(0,10))
$temp = Join-Path $PSScriptRoot ('.env.verify.' + $project)
$bytes = New-Object byte[] 48; $rng = [Security.Cryptography.RandomNumberGenerator]::Create(); try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
$cfg = (Get-Content .env.example -Raw) -replace '(?m)^JWT_SECRET=.*$', ('JWT_SECRET=' + [Convert]::ToBase64String($bytes))
[IO.File]::WriteAllText($temp,$cfg,(New-Object Text.UTF8Encoding($false)))
try {
  docker compose -p $project --env-file $temp config --quiet; Check
  docker compose -p $project --env-file $temp up -d --build --wait --wait-timeout 300; Check
  $env:E2E_BASE_URL='http://localhost:8081'
  Push-Location e2e
  try { npx playwright test; Check } finally { Pop-Location; Remove-Item Env:E2E_BASE_URL -ErrorAction SilentlyContinue }
  Write-Host 'Local validation commands passed. External security review and load tests remain separate.'
} finally {
  docker compose -p $project --env-file $temp down -v
  Remove-Item $temp -Force -ErrorAction SilentlyContinue
}
