#!/usr/bin/env bash
# StageFlow — consistent MySQL backup + uploaded files, with retention.
# Usage (on the server, from the project folder):
#   ./scripts/backup.sh                      # production stack (docker-compose.prod.yml, .env.prod)
#   COMPOSE_FILE=docker-compose.yml ENV_FILE=.env ./scripts/backup.sh   # dev stack
# Schedule nightly with cron:  15 2 * * * cd /opt/stageflow && ./scripts/backup.sh >> backups/backup.log 2>&1
set -euo pipefail

COMPOSE_FILE="${COMPOSE_FILE:-docker-compose.prod.yml}"
ENV_FILE="${ENV_FILE:-.env.prod}"
# Read only the two keys we need (sourcing the file would break on values like "StageFlow <no-reply@…>").
env_value() { [ -f "$ENV_FILE" ] && grep -E "^$1=" "$ENV_FILE" | tail -n 1 | cut -d= -f2- || true; }
BACKUP_DIR="${BACKUP_DIR:-$(env_value BACKUP_DIR)}"; BACKUP_DIR="${BACKUP_DIR:-./backups}"
RETENTION="${BACKUP_RETENTION_DAYS:-$(env_value BACKUP_RETENTION_DAYS)}"; RETENTION="${RETENTION:-14}"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
dc() { docker compose -f "$COMPOSE_FILE" --env-file "$ENV_FILE" "$@"; }

mkdir -p "$BACKUP_DIR"
umask 077   # backups contain personal data: readable by the owner only

# --single-transaction: consistent InnoDB snapshot without locking the tables (the app keeps running).
# The root password is read INSIDE the container from its own environment (never on the host command line).
dc exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysqldump -uroot --single-transaction --routines --triggers --events --set-gtid-purged=OFF stageflow' \
  | gzip -9 > "$BACKUP_DIR/stageflow-db-$STAMP.sql.gz"

# Uploaded CVs / logos (named volume mounted at /data/uploads in the backend container).
dc exec -T backend tar -C /data -czf - uploads > "$BACKUP_DIR/stageflow-uploads-$STAMP.tar.gz"

# Sanity check: the dump must be a valid gzip and end with mysqldump's completion marker.
gzip -t "$BACKUP_DIR/stageflow-db-$STAMP.sql.gz"
gzip -dc "$BACKUP_DIR/stageflow-db-$STAMP.sql.gz" | tail -n 1 | grep -q "Dump completed" \
  || { echo "ERROR: incomplete dump" >&2; exit 1; }

find "$BACKUP_DIR" -name 'stageflow-*.gz' -type f -mtime +"$RETENTION" -delete
echo "Backup OK: $BACKUP_DIR/stageflow-db-$STAMP.sql.gz (+ uploads). Retention: $RETENTION days."
echo "Copy backups OFF the server too (another machine / object storage): a backup on the same disk is not a backup."
