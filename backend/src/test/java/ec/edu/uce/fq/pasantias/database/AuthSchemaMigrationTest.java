
package ec.edu.uce.fq.pasantias.database;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.ResultSet;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class AuthSchemaMigrationTest {

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:16-alpine")
                    .withDatabaseName("pasantias_auth_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    private Connection connection;
    private UUID usuarioId;

    // =====================================================
    // TEST ENVIRONMENT
    // =====================================================

    @BeforeAll
    static void migrateDatabase() {

        Flyway.configure()
                .dataSource(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword()
                )
                .locations("classpath:db/migration")
                .target("3")
                .load()
                .migrate();
    }

    @BeforeEach
    void prepareTest() throws SQLException {

        connection = DriverManager.getConnection(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword()
        );

        connection.setAutoCommit(false);

        usuarioId = UUID.randomUUID();

        try (var statement = connection.prepareStatement("""
                INSERT INTO usuario (
                    id,
                    cedula,
                    nombres,
                    apellidos,
                    correo,
                    password_hash
                )
                VALUES (?, ?, ?, ?, ?, ?)
                """)) {

            statement.setObject(1, usuarioId);
            statement.setString(2, "0000000001");
            statement.setString(3, "Usuario");
            statement.setString(4, "Prueba");
            statement.setString(5, "usuario@example.test");
            statement.setString(6, "fictional_test_hash");

            statement.executeUpdate();
        }
    }

    @AfterEach
    void rollbackTest() throws SQLException {

        if (connection != null) {
            try {
                connection.rollback();
            } finally {
                connection.close();
            }
        }
    }

    // =====================================================
    // SUPPORT METHODS
    // =====================================================

    private void executeSql(String sql) throws SQLException {

        try (var statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private void assertSqlState(
            String expectedState,
            String sql
    ) {

        SQLException exception = assertThrows(
                SQLException.class,
                () -> executeSql(sql)
        );

        assertEquals(
                expectedState,
                exception.getSQLState()
        );
    }

    private UUID createRefreshToken(String hash)
            throws SQLException {

        UUID tokenId = UUID.randomUUID();

        try (var statement = connection.prepareStatement("""
                INSERT INTO refresh_token (
                    id,
                    usuario_id,
                    token_hash,
                    emitido_en,
                    expira_en,
                    ip
                )
                VALUES (
                    ?, ?, ?, now(),
                    now() + interval '8 hours',
                    '127.0.0.1'
                )
                """)) {

            statement.setObject(1, tokenId);
            statement.setObject(2, usuarioId);
            statement.setString(3, hash);

            assertEquals(1, statement.executeUpdate());
        }

        return tokenId;
    }

    private boolean isTokenRevoked(UUID tokenId)
            throws SQLException {

        try (var statement = connection.prepareStatement("""
                SELECT revocado_en IS NOT NULL AS revocado
                FROM refresh_token
                WHERE id = ?
                """)) {

            statement.setObject(1, tokenId);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());

                return result.getBoolean("revocado");
            }
        }
    }

    // =====================================================
    // TEST 01: AUTHENTICATION DEFAULT VALUES
    // =====================================================

    @Test
    void shouldSetAuthenticationDefaultValues()
            throws SQLException {

        try (var statement = connection.prepareStatement("""
                SELECT activo,
                       intentos_fallidos,
                       debe_cambiar_password,
                       auth_origen,
                       ultimo_acceso
                FROM usuario
                WHERE id = ?
                """)) {

            statement.setObject(1, usuarioId);

            try (ResultSet result = statement.executeQuery()) {

                assertTrue(result.next());

                assertTrue(result.getBoolean("activo"));

                assertEquals(
                        0,
                        result.getInt("intentos_fallidos")
                );

                assertTrue(
                        result.getBoolean("debe_cambiar_password")
                );

                assertEquals(
                        "LOCAL",
                        result.getString("auth_origen")
                );

                assertNull(result.getObject("ultimo_acceso"));
            }
        }
    }

    // =====================================================
    // TEST 02: NEGATIVE FAILED ATTEMPTS
    // =====================================================

    @Test
    void shouldRejectNegativeFailedAttempts() {

        assertSqlState(
                "23514",
                """
                UPDATE usuario
                SET intentos_fallidos = -1
                WHERE id = '%s'
                """.formatted(usuarioId)
        );
    }

    // =====================================================
    // TEST 03: INVALID AUTHENTICATION PROVIDER
    // =====================================================

    @Test
    void shouldRejectInvalidAuthenticationProvider() {

        assertSqlState(
                "23514",
                """
                UPDATE usuario
                SET auth_origen = 'INVALID'
                WHERE id = '%s'
                """.formatted(usuarioId)
        );
    }

    // =====================================================
    // TEST 04: EMPTY PASSWORD HASH
    // =====================================================

    @Test
    void shouldRejectEmptyPasswordHash() {

        assertSqlState(
                "23514",
                """
                UPDATE usuario
                SET password_hash = ''
                WHERE id = '%s'
                """.formatted(usuarioId)
        );
    }

    // =====================================================
    // TEST 05: INITIAL SYSTEM PARAMETERS
    // =====================================================

    @Test
    void shouldInitializeAuthenticationParameters()
            throws SQLException {

        try (
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                    SELECT clave, valor
                    FROM parametro_sistema
                    WHERE clave IN (
                        'INTENTOS_BLOQUEO',
                        'BLOQUEO_MIN'
                    )
                    ORDER BY clave
                    """)
        ) {

            assertTrue(result.next());
            assertEquals("BLOQUEO_MIN", result.getString("clave"));
            assertEquals("15", result.getString("valor"));

            assertTrue(result.next());
            assertEquals("INTENTOS_BLOQUEO", result.getString("clave"));
            assertEquals("5", result.getString("valor"));

            assertFalse(result.next());
        }
    }

    // =====================================================
    // TEST 06: INVALID SYSTEM PARAMETER
    // =====================================================

    @Test
    void shouldRejectInvalidLockoutDuration() {

        assertSqlState(
                "23514",
                """
                UPDATE parametro_sistema
                SET valor = '-15'
                WHERE clave = 'BLOQUEO_MIN'
                """
        );
    }

    // =====================================================
    // TEST 07: VALID REFRESH TOKEN
    // =====================================================

    @Test
    void shouldStoreValidRefreshToken() throws SQLException {

        UUID tokenId = createRefreshToken("a".repeat(64));

        assertFalse(isTokenRevoked(tokenId));
    }

    // =====================================================
    // TEST 08: INVALID TOKEN HASH
    // =====================================================

    @Test
    void shouldRejectInvalidRefreshTokenHash() {

        SQLException exception = assertThrows(
                SQLException.class,
                () -> createRefreshToken("invalid_hash")
        );

        assertEquals("23514", exception.getSQLState());
    }

    // =====================================================
    // TEST 09: DUPLICATE TOKEN HASH
    // =====================================================

    @Test
    void shouldRejectDuplicateRefreshTokenHash()
            throws SQLException {

        String hash = "b".repeat(64);

        createRefreshToken(hash);

        SQLException exception = assertThrows(
                SQLException.class,
                () -> createRefreshToken(hash)
        );

        assertEquals("23505", exception.getSQLState());
    }

    // =====================================================
    // TEST 10: INVALID TOKEN EXPIRATION
    // =====================================================

    @Test
    void shouldRejectInvalidExpiration() {

        assertSqlState(
                "23514",
                """
                INSERT INTO refresh_token (
                    id,
                    usuario_id,
                    token_hash,
                    emitido_en,
                    expira_en
                )
                VALUES (
                    '%s',
                    '%s',
                    '%s',
                    now(),
                    now() - interval '1 hour'
                )
                """.formatted(
                        UUID.randomUUID(),
                        usuarioId,
                        "c".repeat(64)
                )
        );
    }

    // =====================================================
    // TEST 11: INVALID USER RELATIONSHIP
    // =====================================================

    @Test
    void shouldRejectTokenForNonexistentUser() {

        assertSqlState(
                "23503",
                """
                INSERT INTO refresh_token (
                    id,
                    usuario_id,
                    token_hash,
                    expira_en
                )
                VALUES (
                    '%s',
                    '%s',
                    '%s',
                    now() + interval '8 hours'
                )
                """.formatted(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "d".repeat(64)
                )
        );
    }

    // =====================================================
    // TEST 12: PASSWORD CHANGE REVOCATION
    // =====================================================

    @Test
    void shouldRevokeTokensAfterPasswordChange()
            throws SQLException {

        UUID firstToken = createRefreshToken("e".repeat(64));
        UUID secondToken = createRefreshToken("f".repeat(64));

        assertFalse(isTokenRevoked(firstToken));
        assertFalse(isTokenRevoked(secondToken));

        executeSql("""
                UPDATE usuario
                SET password_hash = 'new_fictional_test_hash'
                WHERE id = '%s'
                """.formatted(usuarioId));

        assertTrue(isTokenRevoked(firstToken));
        assertTrue(isTokenRevoked(secondToken));
    }

    // =====================================================
    // TEST 13: USER DEACTIVATION REVOCATION
    // =====================================================

    @Test
    void shouldRevokeTokensAfterUserDeactivation()
            throws SQLException {

        UUID tokenId = createRefreshToken("1".repeat(64));

        assertFalse(isTokenRevoked(tokenId));

        executeSql("""
                UPDATE usuario
                SET activo = FALSE
                WHERE id = '%s'
                """.formatted(usuarioId));

        assertTrue(isTokenRevoked(tokenId));
    }

    // =====================================================
    // TEST 14: UNRELATED USER UPDATE
    // =====================================================

    @Test
    void shouldNotRevokeTokensAfterUnrelatedUpdate()
            throws SQLException {

        UUID tokenId = createRefreshToken("2".repeat(64));

        executeSql("""
                UPDATE usuario
                SET nombres = 'Nombre actualizado'
                WHERE id = '%s'
                """.formatted(usuarioId));

        assertFalse(isTokenRevoked(tokenId));
    }

    // =====================================================
    // TEST 15: INVALID REVOCATION TIMESTAMP
    // =====================================================

    @Test
    void shouldRejectInvalidRevocationTimestamp()
            throws SQLException {

        UUID tokenId = createRefreshToken("3".repeat(64));

        assertSqlState(
                "23514",
                """
                UPDATE refresh_token
                SET revocado_en = emitido_en - interval '1 hour'
                WHERE id = '%s'
                """.formatted(tokenId)
        );
    }
}
