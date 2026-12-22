# StageFlow — restore a database dump on Windows (PowerShell 7+). Replaces the current data.
# Usage: .\scripts\restore.ps1 -Dump .\backups\stageflow-db-<stamp>.sql.gz [-ComposeFile docker-compose.prod.yml -EnvFile .env.prod]
param(
  [Parameter(Mandatory = $true)][string]$Dump,
  [string]$ComposeFile = "docker-compose.yml",
  [string]$EnvFile = ".env"
)
$ErrorActionPreference = "Stop"
$PSNativeCommandUseErrorActionPreference = $true
$answer = Read-Host "Restore $Dump over the CURRENT database? Type 'restore' to continue"
if ($answer -ne "restore") { Write-Host "Aborted."; exit 1 }

docker compose -f $ComposeFile --env-file $EnvFile stop backend
docker compose -f $ComposeFile --env-file $EnvFile cp $Dump mysql:/tmp/restore.sql.gz
docker compose -f $ComposeFile --env-file $EnvFile exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot -e "DROP DATABASE IF EXISTS stageflow; CREATE DATABASE stageflow CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci; GRANT ALL ON stageflow.* TO \"$MYSQL_USER\"@\"%\";" && gzip -dc /tmp/restore.sql.gz | MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot stageflow && rm -f /tmp/restore.sql.gz'
docker compose -f $ComposeFile --env-file $EnvFile start backend
Write-Host "Restore done (uploads: copy the .tar.gz back with 'docker compose cp' if needed)."
