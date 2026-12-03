#!/bin/sh
set -eu
for db in kazik_wallet kazik_payments kazik_games kazik_rewards; do
  echo "creating database $db"
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" -c "CREATE DATABASE $db OWNER \"$POSTGRES_USER\""
done
