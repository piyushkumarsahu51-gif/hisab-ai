#!/bin/sh
# Writes one backup at start, then one every 24 hours
while true; do
  file="/backups/hisab_$(date +%F_%H%M).dump"
  if pg_dump -h db -U hisab -d hisab -Fc -f "$file.part"; then
    mv "$file.part" "$file"
    echo "Backup written: $file"
    find /backups -name 'hisab_*.dump' -mtime +"${KEEP_DAYS:-14}" -delete
    sleep 86400
  else
    rm -f "$file.part"
    echo "Backup FAILED, trying again in an hour" >&2
    sleep 3600
  fi
done
