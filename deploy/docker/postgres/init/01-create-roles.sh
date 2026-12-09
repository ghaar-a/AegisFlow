#!/bin/bash
# Creates the least-privilege roles used by AegisFlow.
# Executed by the official postgres image only on the first initialization of an empty data volume.
set -euo pipefail

psql -v ON_ERROR_STOP=1 \
     --username "$POSTGRES_USER" \
     --dbname "$POSTGRES_DB" \
     -v db_name="$POSTGRES_DB" \
     -v owner_user="$AEGISFLOW_DB_OWNER_USER" \
     -v owner_password="$AEGISFLOW_DB_OWNER_PASSWORD" \
     -v app_user="$AEGISFLOW_DB_APP_USER" \
     -v app_password="$AEGISFLOW_DB_APP_PASSWORD" <<'EOSQL'
-- Schema owner: used only by Flyway.
CREATE ROLE :"owner_user" LOGIN PASSWORD :'owner_password'
    NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION;

-- Runtime role: no privileges by default; each migration grants exactly what it needs.
CREATE ROLE :"app_user" LOGIN PASSWORD :'app_password'
    NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION;

ALTER DATABASE :"db_name" OWNER TO :"owner_user";
REVOKE ALL ON DATABASE :"db_name" FROM PUBLIC;
GRANT CONNECT ON DATABASE :"db_name" TO :"owner_user", :"app_user";

ALTER SCHEMA public OWNER TO :"owner_user";
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO :"app_user";
EOSQL