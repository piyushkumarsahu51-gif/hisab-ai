#!/bin/sh
# Usage: sh reset-password.sh 9876543210
# Confirm it is really that person before you run this.
set -e
cd "$(dirname "$0")"
phone="$1"
echo "$phone" | grep -Eq '^[0-9]{10}$' || { echo "Give a 10 digit mobile number"; exit 1; }
printf 'New password (at least 8 characters): '
stty -echo; read -r password; stty echo; echo
[ "${#password}" -ge 8 ] || { echo "Too short"; exit 1; }
compose="docker compose -f compose.prod.yml"
$compose exec -T db psql -U hisab -d hisab -v ON_ERROR_STOP=1 -v phone="$phone" -v password="$password" <<'SQL'
create extension if not exists pgcrypto;
update app_user set password_hash = crypt(:'password', gen_salt('bf', 10)) where phone = :'phone';
SQL
# Signs everyone out, including anyone who knew the old password
$compose restart backend
echo "Done. UPDATE 1 above means it worked; UPDATE 0 means no such number."
