# Deployment & Operations Guide

## 1. Prerequisites
- Docker Engine & Docker Compose v2
- TLS certificate files placed at `deployment/nginx/certs/server.crt` and `deployment/nginx/certs/server.key` (for local testing, generate a self-signed certificate with OpenSSL).

## 2. Environment Configuration
Copy `deployment/docker/.env.example` to `deployment/docker/.env` and replace all placeholder secrets:
- `DB_PASSWORD`
- `JWT_SECRET` (at least 32 bytes / 256-bit Base64)
- `UPI_WEBHOOK_SECRET`
- `BOOTSTRAP_OWNER_USERNAME` and `BOOTSTRAP_OWNER_PASSWORD` (used only on initial empty-database startup)

## 3. Starting the Stack
```bash
cd deployment/docker
docker compose --env-file .env up -d --build
```
Nginx listens on ports `80` (redirects to HTTPS) and `443`.

## 4. Database Backups & Restore Verification
The `db-backup` service runs `deployment/docker/backup.sh` every 24 hours, writing compressed `pg_dump` archives into `deployment/docker/backups/` and verifying `gzip -t` integrity.

### Manual Backup
```bash
docker compose exec db-backup /usr/local/bin/backup.sh
```

### Restore & Test Recovery
```bash
docker compose exec postgres /bin/sh -c "gunzip -c /backups/<file>.sql.gz | psql -U ethnic_pos -d ethnic_pos -v ON_ERROR_STOP=1"
```
Always test restores against a staging/disposable PostgreSQL container before relying on backups in production.

## 5. Pending Owner Confirmations Before Production Go-Live
Configure these inside **Settings & Admin** and **Loyalty & Discounts** once confirmed with the shop owner:
1. Final shop name, tagline, address, and contact details.
2. GST registration status, GSTIN, pricing mode (inclusive vs exclusive), and product-wise HSN/GST rates.
3. Exact loyalty visit thresholds & percentages.
4. Exchange/return policy and terms & conditions.
5. Payment gateway merchant credentials & thermal/A4 printer calibration.
