
package ec.edu.uce.fq.pasantias.database;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class UuidMigrationTest {

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:16-alpine")
                    .withDatabaseName("pasantias_uuid_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    private static long oldCarreraId;

    // =====================================================
    // TEST ENVIRONMENT
    // =====================================================

    private static Connection connection() throws Exception {

        return DriverManager.getConnection(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword()
        );
    }

    private static void migrateTo(String version) {

        Flyway.configure()
                .dataSource(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword()
                )
                .locations("classpath:db/migration")
                .target(version)
                .load()
                .migrate();
    }

    @BeforeAll
    static void prepareDatabase() throws Exception {

        // Apply the original BIGINT schema.
        migrateTo("1");

        // Insert representative data before migration.
        try (
                Connection connection = connection();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                    INSERT INTO carrera (nombre)
                    VALUES ('Quimica de prueba')
                    RETURNING id
                    """)
        ) {
            assertTrue(result.next());
            oldCarreraId = result.getLong("id");
        }

        // Upgrade the existing database to UUID.
        migrateTo("2");
    }

    // =====================================================
    // TEST 01: UUID PRIMARY KEYS
    // =====================================================

    @Test
    void shouldConvertPrimaryKeysToUuid() throws Exception {

        String[] tables = {
                "usuario",
                "carrera",
                "periodo_academico",
                "entidad_receptora",
                "estudiante",
                "pasantia",
                "documento",
                "revision",
                "aval",
                "firma",
                "plantilla_documento",
                "notificacion",
                "auditoria"
        };

        try (Connection connection = connection()) {

            for (String table : tables) {

                try (
                        var statement = connection.prepareStatement("""
                            SELECT data_type
                            FROM information_schema.columns
                            WHERE table_schema = 'public'
                              AND table_name = ?
                              AND column_name = 'id'
                            """)
                ) {

                    statement.setString(1, table);

                    try (ResultSet result = statement.executeQuery()) {

                        assertTrue(
                                result.next(),
                                "Missing id column in " + table
                        );

                        assertEquals(
                                "uuid",
                                result.getString("data_type"),
                                "Invalid identifier type in " + table
                        );
                    }
                }
            }
        }
    }

    // =====================================================
    // TEST 02: EXISTING DATA PRESERVATION
    // =====================================================

    @Test
    void shouldPreserveExistingData() throws Exception {

        try (
                Connection connection = connection();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                    SELECT id, nombre
                    FROM carrera
                    WHERE nombre = 'Quimica de prueba'
                    """)
        ) {

            assertTrue(result.next());

            assertInstanceOf(
                    UUID.class,
                    result.getObject("id")
            );

            assertEquals(
                    "Quimica de prueba",
                    result.getString("nombre")
            );

            assertFalse(result.next());
        }
    }

    // =====================================================
    // TEST 03: HISTORICAL IDENTIFIER MAPPING
    // =====================================================

    @Test
    void shouldPreserveHistoricalIdentifierMapping()
            throws Exception {

        try (
                Connection connection = connection();
                var statement = connection.prepareStatement("""
                    SELECT m.id_uuid, c.id
                    FROM migracion_uuid_mapeo m
                    JOIN carrera c ON c.id = m.id_uuid
                    WHERE lower(m.entidad) = 'carrera'
                      AND m.id_bigint = ?
                    """)
        ) {

            statement.setLong(1, oldCarreraId);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());

                assertEquals(
                        result.getObject("id_uuid"),
                        result.getObject("id")
                );

                assertFalse(result.next());
            }
        }
    }

    // =====================================================
    // TEST 04: FOREIGN KEY DATA TYPES
    // =====================================================

    @Test
    void shouldConvertForeignKeysToUuid() throws Exception {

        String sql = """
            SELECT COUNT(*) AS total
            FROM information_schema.table_constraints tc
            JOIN information_schema.key_column_usage kcu
                ON tc.constraint_catalog =
                   kcu.constraint_catalog
                AND tc.constraint_schema =
                    kcu.constraint_schema
                AND tc.constraint_name =
                    kcu.constraint_name
                AND tc.table_name = kcu.table_name
            JOIN information_schema.columns col
                ON col.table_schema = kcu.table_schema
                AND col.table_name = kcu.table_name
                AND col.column_name = kcu.column_name
            WHERE tc.constraint_type = 'FOREIGN KEY'
              AND tc.table_schema = 'public'
              AND col.data_type <> 'uuid'
            """;

        try (
                Connection connection = connection();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(sql)
        ) {

            assertTrue(result.next());

            assertEquals(
                    0,
                    result.getInt("total"),
                    "Non-UUID foreign keys were found"
            );
        }
    }

    // =====================================================
    // TEST 05: INDEPENDENT STUDENT IDENTIFIER
    // =====================================================

    @Test
    void shouldCreateIndependentStudentIdentifier()
            throws Exception {

        try (
                Connection connection = connection();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                    SELECT column_name
                    FROM information_schema.columns
                    WHERE table_schema = 'public'
                      AND table_name = 'estudiante'
                      AND data_type = 'uuid'
                      AND column_name IN (
                          'id',
                          'usuario_id',
                          'carrera_id'
                      )
                    """)
        ) {

            int total = 0;

            while (result.next()) {
                total++;
            }

            assertEquals(3, total);
        }
    }

    // =====================================================
    // TEST 06: APPLICATION GENERATED UUID
    // =====================================================

    @Test
    void shouldNotGenerateUuidAutomaticallyInDatabase()
            throws Exception {

        try (
                Connection connection = connection();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                    SELECT column_default
                    FROM information_schema.columns
                    WHERE table_schema = 'public'
                      AND table_name = 'usuario'
                      AND column_name = 'id'
                    """)
        ) {

            assertTrue(result.next());

            assertNull(
                    result.getString("column_default")
            );
        }
    }

    // =====================================================
    // TEST 07: FLYWAY MIGRATION HISTORY
    // =====================================================

    @Test
    void shouldRegisterBothMigrationsSuccessfully()
            throws Exception {

        try (
                Connection connection = connection();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                    SELECT COUNT(*) AS total
                    FROM flyway_schema_history
                    WHERE success = TRUE
                      AND version IN ('1', '2')
                    """)
        ) {

            assertTrue(result.next());

            assertEquals(
                    2,
                    result.getInt("total")
            );
        }
    }

}
