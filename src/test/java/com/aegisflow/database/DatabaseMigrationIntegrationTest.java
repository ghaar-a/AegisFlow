
package com.aegisflow.database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

class DatabaseMigrationIntegrationTest {

    private static final String OWNER_ROLE = "aegisflow_owner";
    private static final String APP_ROLE = "aegisflow_app";

    private static final String OWNER_PASSWORD = "owner-test-password";
    private static final String APP_PASSWORD = "app-test-password";

    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:18"));

    @BeforeAll
    static void setUp() throws Exception {
        POSTGRES.start();

        createDatabaseRoles();
        runMigrations();
    }

    @AfterAll
    static void tearDown() {
        POSTGRES.stop();
    }

    @Test
    void migrationCreatesSchemaOwnedByFlywayRole() throws SQLException {
        try (Connection connection = ownerConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("""
                     SELECT r.rolname
                     FROM pg_namespace n
                     JOIN pg_roles r ON r.oid = n.nspowner
                     WHERE n.nspname = 'aegisflow'
                     """)) {

            assertTrue(result.next());
            assertEquals(OWNER_ROLE, result.getString(1));
            assertFalse(result.next());
        }
    }

    @Test
    void migrationIsRecordedByFlyway() throws SQLException {
        try (Connection connection = ownerConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("""
                     SELECT version, success
                     FROM public.flyway_schema_history
                     WHERE version = '1'
                     """)) {

            assertTrue(result.next());
            assertEquals("1", result.getString("version"));
            assertTrue(result.getBoolean("success"));
            assertFalse(result.next());
        }
    }

    @Test
    void runtimeRoleCanUseSchemaButCannotCreateObjects() throws SQLException {
        try (Connection connection = appConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("""
                     SELECT
                         has_database_privilege(
                             current_user,
                             current_database(),
                             'CONNECT'
                         ) AS can_connect,
                         has_schema_privilege(
                             current_user,
                             'aegisflow',
                             'USAGE'
                         ) AS can_use_schema,
                         has_schema_privilege(
                             current_user,
                             'aegisflow',
                             'CREATE'
                         ) AS can_create_objects
                     """)) {

            assertTrue(result.next());
            assertTrue(result.getBoolean("can_connect"));
            assertTrue(result.getBoolean("can_use_schema"));
            assertFalse(result.getBoolean("can_create_objects"));
        }
    }

    @Test
    void runtimeRoleCannotCreateTables() throws SQLException {
        try (Connection connection = appConnection();
             Statement statement = connection.createStatement()) {

            SQLException exception = assertThrows(
                    SQLException.class,
                    () -> statement.execute("""
                            CREATE TABLE aegisflow.forbidden_table (
                                id UUID PRIMARY KEY
                            )
                            """));

            assertEquals("42501", exception.getSQLState());
        }
    }

    @Test
    void runtimeRoleCannotReadFlywayHistory() throws SQLException {
        try (Connection connection = appConnection();
             Statement statement = connection.createStatement()) {

            SQLException exception = assertThrows(
                    SQLException.class,
                    () -> statement.executeQuery("""
                            SELECT * FROM public.flyway_schema_history
                            """));

            assertEquals("42501", exception.getSQLState());
        }
    }

    @Test
    void postgres18SupportsNativeUuidV7Generation() throws SQLException {
        try (Connection connection = ownerConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("""
                     SELECT uuid_extract_version(uuidv7())
                     """)) {

            assertTrue(result.next());
            assertEquals(7, result.getInt(1));
        }
    }

    private static void createDatabaseRoles() throws SQLException {
        try (Connection connection = adminConnection();
             Statement statement = connection.createStatement()) {

            statement.execute("""
                    CREATE ROLE aegisflow_owner
                    LOGIN PASSWORD 'owner-test-password'
                    NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION
                    """);

            statement.execute("""
                    CREATE ROLE aegisflow_app
                    LOGIN PASSWORD 'app-test-password'
                    NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION
                    """);

            statement.execute("""
                    ALTER DATABASE test OWNER TO aegisflow_owner
                    """);

            statement.execute("""
                    REVOKE ALL ON DATABASE test FROM PUBLIC
                    """);

            statement.execute("""
                    GRANT CONNECT ON DATABASE test
                    TO aegisflow_owner, aegisflow_app
                    """);

            statement.execute("""
                    ALTER SCHEMA public OWNER TO aegisflow_owner
                    """);

            statement.execute("""
                    REVOKE ALL ON SCHEMA public FROM PUBLIC
                    """);

            statement.execute("""
                    GRANT USAGE ON SCHEMA public TO aegisflow_app
                    """);
        }
    }

    private static void runMigrations() {
        Flyway.configure()
                .dataSource(
                        POSTGRES.getJdbcUrl(),
                        OWNER_ROLE,
                        OWNER_PASSWORD)
                .locations("classpath:db/migration")
                .schemas("public")
                .defaultSchema("public")
                .placeholders(Map.of("app_role", APP_ROLE))
                .load()
                .migrate();
    }

    private static Connection adminConnection() throws SQLException {
        return DriverManager.getConnection(
                POSTGRES.getJdbcUrl(),
                POSTGRES.getUsername(),
                POSTGRES.getPassword());
    }

    private static Connection ownerConnection() throws SQLException {
        return DriverManager.getConnection(
                POSTGRES.getJdbcUrl(),
                OWNER_ROLE,
                OWNER_PASSWORD);
    }

    private static Connection appConnection() throws SQLException {
        return DriverManager.getConnection(
                POSTGRES.getJdbcUrl(),
                APP_ROLE,
                APP_PASSWORD);
    }
}
