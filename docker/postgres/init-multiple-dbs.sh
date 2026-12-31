#!/bin/bash
# =================================================================
# Crea múltiples bases de datos en un único servidor PostgreSQL.
# La variable POSTGRES_MULTIPLE_DATABASES debe contener los nombres
# separados por comas: "db_triage,db_asistente"
# =================================================================

set -e
set -u

create_database() {
    local db=$1
    echo "  Creando base de datos: $db"
    psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" <<-EOSQL
        CREATE DATABASE $db;
        GRANT ALL PRIVILEGES ON DATABASE $db TO $POSTGRES_USER;
EOSQL
}

if [ -n "${POSTGRES_MULTIPLE_DATABASES:-}" ]; then
    echo "==> Inicializando bases de datos adicionales: $POSTGRES_MULTIPLE_DATABASES"
    for db in $(echo "$POSTGRES_MULTIPLE_DATABASES" | tr ',' ' '); do
        create_database "$db"
    done
    echo "==> Bases de datos creadas correctamente."
fi
