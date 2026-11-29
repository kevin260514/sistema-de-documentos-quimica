
package ec.edu.uce.fq.pasantias.database;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class FlywayMigrationTest {

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:16-alpine")
                    .withDatabaseName("pasantias_flyway_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    private static Flyway flyway;

    // =====================================================
    // TEST ENVIRONMENT
    // =====================================================

    @BeforeAll
    static void prepareDatabase() {

        flyway = Flyway.configure()
                .dataSource(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword()
                )
                .locations("classpath:db/migration")
                .target("3")
                .load();

        var result = flyway.migrate();

        assertEquals(3, result.migrationsExecuted);
    }

    private Connection connection() throws SQLException {

        return DriverManager.getConnection(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword()
        );
    }

    // =====================================================
    // TEST 01: MIGRATION ORDER
    // =====================================================

    @Test
    void shouldApplyMigrationsInCorrectOrder()
            throws SQLException {

        List<String> versions = new ArrayList<>();

        try (
                Connection connection = connection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                    SELECT version
                    FROM flyway_schema_history
                    WHERE version IS NOT NULL
                    ORDER BY installed_rank
                    """)
        ) {

            while (result.next()) {
                versions.add(result.getString("version"));
            }
        }

        assertEquals(
                List.of("1", "2", "3"),
                versions
        );
    }

    // =====================================================
    // TEST 02: SUCCESSFUL MIGRATIONS
    // =====================================================

    @Test
    void shouldRegisterAllMigrationsSuccessfully()
            throws SQLException {

        try (
                Connection connection = connection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                    SELECT COUNT(*) AS total
                    FROM flyway_schema_history
                    WHERE success = TRUE
                      AND version IS NOT NULL
                    """)
        ) {

            assertTrue(result.next());
            assertEquals(3, result.getInt("total"));
        }
    }

    // =====================================================
    // TEST 03: FAILED MIGRATIONS
    // =====================================================

    @Test
    void shouldNotContainFailedMigrations()
            throws SQLException {

        try (
                Connection connection = connection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                    SELECT COUNT(*) AS total
                    FROM flyway_schema_history
                    WHERE success = FALSE
                    """)
        ) {

            assertTrue(result.next());
            assertEquals(0, result.getInt("total"));
        }
    }

    // =====================================================
    // TEST 04: CHECKSUM REGISTRATION
    // =====================================================

    @Test
    void shouldRegisterMigrationChecksums()
            throws SQLException {

        int total = 0;

        try (
                Connection connection = connection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                    SELECT version, checksum
                    FROM flyway_schema_history
                    WHERE version IS NOT NULL
                    ORDER BY installed_rank
                    """)
        ) {

            while (result.next()) {

                assertNotNull(
                        result.getObject("checksum"),
                        "Missing checksum for migration "
                                + result.getString("version")
                );

                total++;
            }
        }

        assertEquals(3, total);
    }

    // =====================================================
    // TEST 05: MIGRATION VALIDATION
    // =====================================================

    @Test
    void shouldValidateMigrationChecksums() {

        var result = flyway.validateWithResult();

        assertTrue(result.validationSuccessful);
    }

    // =====================================================
    // TEST 06: CURRENT DATABASE VERSION
    // =====================================================

    @Test
    void shouldReportVersionThree() {

        var currentMigration = flyway.info().current();

        assertNotNull(currentMigration);

        assertEquals(
                "3",
                currentMigration.getVersion().getVersion()
        );
    }

    // =====================================================
    // TEST 07: MIGRATION IDEMPOTENCY
    // =====================================================

    @Test
    void shouldNotReapplyExistingMigrations() {

        var result = flyway.migrate();

        assertEquals(
                0,
                result.migrationsExecuted
        );
    }

    // =====================================================
    // TEST 08: AUTHENTICATION TABLES
    // =====================================================

    @Test
    void shouldCreateAuthenticationTables()
            throws SQLException {

        List<String> tables = new ArrayList<>();

        try (
                Connection connection = connection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                    SELECT table_name
                    FROM information_schema.tables
                    WHERE table_schema = 'public'
                      AND table_name IN (
                          'usuario',
                          'usuario_rol',
                          'refresh_token',
                          'parametro_sistema'
                      )
                    ORDER BY table_name
                    """)
        ) {

            while (result.next()) {
                tables.add(result.getString("table_name"));
            }
        }

        assertEquals(
                List.of(
                        "parametro_sistema",
                        "refresh_token",
                        "usuario",
                        "usuario_rol"
                ),
                tables
        );
    }

    // =====================================================
    // TEST 09: AUTHENTICATION TRIGGER
    // =====================================================

    @Test
    void shouldRegisterSessionRevocationTrigger()
            throws SQLException {

        try (
                Connection connection = connection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                    SELECT COUNT(*) AS total
                    FROM pg_trigger
                    WHERE tgname = 'tg_usuario_revocar_sesiones'
                      AND tgrelid = 'public.usuario'::regclass
                      AND NOT tgisinternal
                      AND tgenabled IN ('O', 'A')
                    """)
        ) {

            assertTrue(result.next());
            assertEquals(1, result.getInt("total"));
        }
    }
}
