#!/usr/bin/env bash
set -euo pipefail

/opt/mssql-tools18/bin/sqlcmd -C -S mssql -U sa -P "${MSSQL_SA_PASSWORD}" -Q "
IF NOT EXISTS (SELECT * FROM sys.databases WHERE name = 'demo')
CREATE DATABASE demo;
"

echo "demo database is ready"
