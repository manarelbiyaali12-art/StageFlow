#!/usr/bin/env bash
# StageFlow — restore a database dump (and optionally the uploads archive).
# Usage: ./scripts/restore.sh backups/stageflow-db-<stamp>.sql.gz [backups/stageflow-uploads-<stamp>.tar.gz]
# WARNING: replaces the current data. The backend is stopped during the restore.
set -euo pipefail

DB_DUMP="${1:?Usage: restore.sh <db.sql.gz> [uploads.tar.gz]}"
UPLOADS="${2:-}"
COMPOSE_FILE="${COMPOSE_FILE:-docker-compose.prod.yml}"
ENV_FILE="${ENV_FILE:-.env.prod}"
dc() { docker compose -f "$COMPOSE_FILE" --env-file "$ENV_FILE" "$@"; }

gzip -t "$DB_DUMP"
read -r -p "Restore $DB_DUMP over the CURRENT database? Type 'restore' to continue: " answer
[ "$answer" = "restore" ] || { echo "Aborted."; exit 1; }

dc stop backend
dc exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot -e "DROP DATABASE IF EXISTS stageflow; CREATE DATABASE stageflow CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci; GRANT ALL ON stageflow.* TO \"$MYSQL_USER\"@\"%\";"'
gzip -dc "$DB_DUMP" | dc exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot stageflow'

if [ -n "$UPLOADS" ]; then
  # The backend container is stopped: use a throw-away container on the same volume.
  dc run --rm --no-deps -T --entrypoint sh backend -c 'rm -rf /data/uploads/* && tar -C /data -xzf -' < "$UPLOADS"
fi

# Flyway validates the restored schema history at start-up (and applies newer migrations if the dump is older).
dc start backend
echo "Restore done. Check: docker compose -f $COMPOSE_FILE logs -f backend"
