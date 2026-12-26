#!/bin/sh
# Crea los roles de PostgreSQL con privilegio mínimo. Se ejecuta una sola vez, con el superusuario.
set -eu
psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" \
  -v db="$POSTGRES_DB" -v owner_pw="$GATEWAY_OWNER_PASSWORD" -v app_pw="$GATEWAY_APP_PASSWORD" -v core_pw="$CORE_READER_PASSWORD" <<'SQL'
CREATE ROLE gateway_owner LOGIN PASSWORD :'owner_pw';  -- solo Flyway
CREATE ROLE gateway_app   LOGIN PASSWORD :'app_pw';    -- la pasarela en ejecución
CREATE ROLE core_reader   LOGIN PASSWORD :'core_pw';   -- lectura de vistas del core y de la central
ALTER ROLE core_reader SET default_transaction_read_only = on;
ALTER ROLE core_reader SET statement_timeout = '3s';
ALTER ROLE gateway_app SET statement_timeout = '10s';
REVOKE ALL ON DATABASE :"db" FROM PUBLIC;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT CONNECT, CREATE ON DATABASE :"db" TO gateway_owner;
GRANT CONNECT ON DATABASE :"db" TO gateway_app, core_reader;
GRANT USAGE, CREATE ON SCHEMA public TO gateway_owner;
SQL
