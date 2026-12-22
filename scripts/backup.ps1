# StageFlow — MySQL + uploads backup for Windows (PowerShell 7+, Docker Desktop).
# Usage:  .\scripts\backup.ps1                        (dev stack: docker-compose.yml + .env)
#         .\scripts\backup.ps1 -ComposeFile docker-compose.prod.yml -EnvFile .env.prod
param(
  [string]$ComposeFile = "docker-compose.yml",
  [string]$EnvFile = ".env",
  [string]$BackupDir = ".\backups",
  [int]$RetentionDays = 14
)
$ErrorActionPreference = "Stop"
$PSNativeCommandUseErrorActionPreference = $true
New-Item -ItemType Directory -Force -Path $BackupDir | Out-Null
$stamp = (Get-Date).ToUniversalTime().ToString("yyyyMMddTHHmmssZ")
$db = Join-Path $BackupDir "stageflow-db-$stamp.sql.gz"
$up = Join-Path $BackupDir "stageflow-uploads-$stamp.tar.gz"

# Compression happens INSIDE the container: PowerShell pipes would corrupt binary data.
docker compose -f $ComposeFile --env-file $EnvFile exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysqldump -uroot --single-transaction --routines --triggers --events --set-gtid-purged=OFF stageflow | gzip -9 > /tmp/db.sql.gz'
docker compose -f $ComposeFile --env-file $EnvFile cp mysql:/tmp/db.sql.gz $db
docker compose -f $ComposeFile --env-file $EnvFile exec -T mysql rm -f /tmp/db.sql.gz
docker compose -f $ComposeFile --env-file $EnvFile exec -T backend tar -C /data -czf /tmp/uploads.tar.gz uploads
docker compose -f $ComposeFile --env-file $EnvFile cp backend:/tmp/uploads.tar.gz $up
docker compose -f $ComposeFile --env-file $EnvFile exec -T backend rm -f /tmp/uploads.tar.gz

Get-ChildItem $BackupDir -Filter "stageflow-*.gz" | Where-Object { $_.LastWriteTime -lt (Get-Date).AddDays(-$RetentionDays) } | Remove-Item
Write-Host "Backup OK: $db (+ uploads). Keep a copy on another machine."
