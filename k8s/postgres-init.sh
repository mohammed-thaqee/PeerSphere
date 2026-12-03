#!/bin/sh
set -eu

# Runs only when PostgreSQL initializes an empty data directory.
psql --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  --set=db_password="$DB_PASSWORD" <<'SQL'
SELECT format('CREATE ROLE identity LOGIN PASSWORD %L', :'db_password') \gexec
SELECT format('CREATE ROLE learning LOGIN PASSWORD %L', :'db_password') \gexec
SELECT format('CREATE ROLE community LOGIN PASSWORD %L', :'db_password') \gexec
SELECT format('CREATE ROLE contribution LOGIN PASSWORD %L', :'db_password') \gexec
CREATE DATABASE identity_db OWNER identity;
CREATE DATABASE learning_db OWNER learning;
CREATE DATABASE community_db OWNER community;
CREATE DATABASE contribution_db OWNER contribution;
SQL
