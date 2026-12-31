#!/bin/sh
set -eu

TIMESTAMP=$(date +"%Y%m%d_%H%M%S")
BACKUP_DIR="${BACKUP_DIR:-/backups}"
DB_HOST="${DB_HOST:-postgres}"
DB_PORT="${DB_PORT:-5432}"
DB_NAME="${POSTGRES_DB:-ethnic_pos}"
DB_USER="${DB_USERNAME:-ethnic_pos}"
RETENTION_DAYS="${RETENTION_DAYS:-14}"

mkdir -p "$BACKUP_DIR"
OUT_FILE="$BACKUP_DIR/ethnic_pos_${TIMESTAMP}.sql.gz"

echo "[backup] Dumping $DB_NAME to $OUT_FILE ..."
pg_dump -h "$DB_HOST" -p "$DB_PORT" -U "$DB_USER" -d "$DB_NAME" --no-owner --no-privileges | gzip > "$OUT_FILE"

# Verify backup archive integrity
gzip -t "$OUT_FILE"
echo "[backup] Verified gzip integrity for $OUT_FILE"

# Prune older backups beyond retention window
find "$BACKUP_DIR" -name "ethnic_pos_*.sql.gz" -type f -mtime +"$RETENTION_DAYS" -delete
echo "[backup] Completed successfully."
