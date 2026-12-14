
-- The application role must exist before Flyway applies the initial migration.
-- The dedicated DatabaseMigrationIntegrationTest verifies the actual role split.
CREATE ROLE aegisflow_app
    NOLOGIN
    NOSUPERUSER
    NOCREATEDB
    NOCREATEROLE
    NOREPLICATION;
