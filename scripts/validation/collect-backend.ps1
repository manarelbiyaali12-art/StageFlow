# Run from a dev workstation with JDK 25, Maven and Docker. No production database.
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '../..')
$root = (Get-Location).Path
$evidence = Join-Path $root ('deliverables/validation/local-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Path $evidence | Out-Null
Get-Command java,mvn,docker -ErrorAction Stop | Out-Null
Push-Location backend
$code = 1
try {
  # Maven's own file logger preserves the entire Surefire diagnosis, including the fourth failure.
  & mvn -B -l (Join-Path $evidence 'maven-verify.log') clean verify
  $code = $LASTEXITCODE
} finally {
  if (Test-Path target/surefire-reports) { Copy-Item -Recurse target/surefire-reports $evidence }
  if (Test-Path target/site/jacoco) { Copy-Item -Recurse target/site/jacoco $evidence }
  Pop-Location
}
Set-Content (Join-Path $evidence 'exit-code.txt') $code
Write-Host "Evidence: $evidence"
exit $code
