#!/bin/sh
# Usage: sh restore.sh backups/hisab_2026-12-26_0200.dump
# Replaces the live data with the backup.
set -e
file="$(realpath "$1")"
cd "$(dirname "$0")"
[ -f "$file" ] || { echo "No such file: $1"; exit 1; }
printf 'This replaces all current data. Type yes to continue: '
read -r answer
[ "$answer" = yes ] || exit 1
compose="docker compose -f compose.prod.yml"
$compose stop backend
$compose exec -T db pg_restore -U hisab -d hisab --clean --if-exists --single-transaction < "$file"
$compose start backend
echo "Restored."
