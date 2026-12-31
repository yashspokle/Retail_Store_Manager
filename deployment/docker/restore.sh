#!/bin/sh
set -eu

if [ "$#" -lt 1 ]; then
  echo "Usage: $0 <path-to-backup.sql.gz>"
  exit 1
fi

BACKUP_FILE="$1"
DB_HOST="${DB_HOST:-postgres}"
DB_PORT="${DB_PORT:-5432}"
DB_NAME="${POSTGRES_DB:-ethnic_pos}"
DB_USER="${DB_USERNAME:-ethnic_pos}"

if [ ! -f "$BACKUP_FILE" ]; then
  echo "Backup file not found: $BACKUP_FILE"
  exit 1
fi

echo "[restore] Verifying archive $BACKUP_FILE ..."
gzip -t "$BACKUP_FILE"

echo "[restore] Restoring $BACKUP_FILE into $DB_NAME on $DB_HOST:$DB_PORT ..."
gunzip -c "$BACKUP_FILE" | psql -h "$DB_HOST" -p "$DB_PORT" -U "$DB_USER" -d "$DB_NAME" -v ON_ERROR_STOP=1
echo "[restore] Restore completed and verified."
