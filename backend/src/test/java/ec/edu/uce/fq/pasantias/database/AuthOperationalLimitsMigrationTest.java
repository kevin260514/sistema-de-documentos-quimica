
package ec.edu.uce.fq.pasantias.database;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class AuthOperationalLimitsMigrationTest {

    private static final String P09 =
        "INTENTOS_BLOQUEO";

    private static final String P10 =
        "BLOQUEO_MIN";

    @Container
    private static final PostgreSQLContainer postgres =
        new PostgreSQLContainer("postgres:16-alpine")
            .withDatabaseName("pasantias_v4_test")
            .withUsername("test_user")
            .withPassword("test_password");

    @BeforeEach
    void prepararBaseDeDatos() {

        Flyway flyway = configurarFlyway("3");

        flyway.clean();

        var resultado = flyway.migrate();

        assertEquals(
            3,
            resultado.migrationsExecuted
        );

        assertEquals(
            "3",
            obtenerVersionActual()
        );
    }

    // Migracion y conservacion de datos

    @Test
    @DisplayName("Debe migrar correctamente desde V3 hasta V4")
    void debeMigrarDesdeV3HastaV4() {

        ejecutarMigracionV4();

        assertEquals(
            "4",
            obtenerVersionActual()
        );
    }

    @Test
    @DisplayName("Debe conservar los parametros predeterminados")
    void debeConservarParametrosPredeterminados()
            throws SQLException {

        ejecutarMigracionV4();

        assertAll(
            () -> assertEquals(
                "5",
                consultarParametro(P09)
            ),
            () -> assertEquals(
                "15",
                consultarParametro(P10)
            )
        );
    }

    @Test
    @DisplayName("Debe conservar configuraciones personalizadas validas")
    void debeConservarConfiguracionPersonalizada()
            throws SQLException {

        actualizarParametro(P09, "7");
        actualizarParametro(P10, "45");

        ejecutarMigracionV4();

        assertAll(
            () -> assertEquals(
                "7",
                consultarParametro(P09)
            ),
            () -> assertEquals(
                "45",
                consultarParametro(P10)
            )
        );
    }

    @Test
    @DisplayName("Debe conservar configuraciones validas con ceros a la izquierda")
    void debeConservarCerosALaIzquierda()
            throws SQLException {

        actualizarParametro(P09, "00005");
        actualizarParametro(P10, "000000015");

        ejecutarMigracionV4();

        assertAll(
            () -> assertEquals(
                "00005",
                consultarParametro(P09)
            ),
            () -> assertEquals(
                "000000015",
                consultarParametro(P10)
            )
        );
    }

    // Configuraciones validas posteriores a V4

    @ParameterizedTest
    @CsvSource({
        "INTENTOS_BLOQUEO, 3",
        "INTENTOS_BLOQUEO, 5",
        "INTENTOS_BLOQUEO, 10",
        "INTENTOS_BLOQUEO, 00005",
        "BLOQUEO_MIN, 5",
        "BLOQUEO_MIN, 15",
        "BLOQUEO_MIN, 60",
        "BLOQUEO_MIN, 000000015"
    })
    @DisplayName("Debe admitir configuraciones dentro de los limites operativos")
    void debeAceptarValoresValidos(
        String clave,
        String valor
    ) throws SQLException {

        ejecutarMigracionV4();

        actualizarParametro(
            clave,
            valor
        );

        assertEquals(
            valor,
            consultarParametro(clave)
        );
    }

    // Configuraciones invalidas posteriores a V4

    @ParameterizedTest
    @CsvSource({
        "INTENTOS_BLOQUEO, 0",
        "INTENTOS_BLOQUEO, 1",
        "INTENTOS_BLOQUEO, 2",
        "INTENTOS_BLOQUEO, 11",
        "INTENTOS_BLOQUEO, 32767",
        "INTENTOS_BLOQUEO, 000005",
        "INTENTOS_BLOQUEO, abc",
        "BLOQUEO_MIN, 0",
        "BLOQUEO_MIN, 1",
        "BLOQUEO_MIN, 4",
        "BLOQUEO_MIN, 61",
        "BLOQUEO_MIN, 999999999",
        "BLOQUEO_MIN, 0000000015",
        "BLOQUEO_MIN, abc"
    })
    @DisplayName("Debe rechazar configuraciones incompatibles con V4")
    void debeRechazarValoresInvalidos(
        String clave,
        String valor
    ) throws SQLException {

        ejecutarMigracionV4();

        String valorAnterior =
            consultarParametro(clave);

        SQLException exception =
            assertThrows(
                SQLException.class,
                () -> actualizarParametro(
                    clave,
                    valor
                )
            );

        assertAll(
            () -> assertEquals(
                "23514",
                exception.getSQLState()
            ),
            () -> assertEquals(
                valorAnterior,
                consultarParametro(clave)
            )
        );
    }

    @ParameterizedTest
    @CsvSource({
        "INTENTOS_BLOQUEO",
        "BLOQUEO_MIN"
    })
    @DisplayName("Debe rechazar valores nulos en parametros de autenticacion")
    void debeRechazarValoresNulos(
        String clave
    ) throws SQLException {

        ejecutarMigracionV4();

        String valorAnterior =
            consultarParametro(clave);

        SQLException exception =
            assertThrows(
                SQLException.class,
                () -> actualizarParametro(
                    clave,
                    null
                )
            );

        assertAll(
            () -> assertEquals(
                "23514",
                exception.getSQLState()
            ),
            () -> assertEquals(
                valorAnterior,
                consultarParametro(clave)
            )
        );
    }

    // Rollback ante configuraciones preexistentes invalidas

    @ParameterizedTest
    @CsvSource({
        "INTENTOS_BLOQUEO, 1",
        "INTENTOS_BLOQUEO, 2",
        "INTENTOS_BLOQUEO, 11",
        "INTENTOS_BLOQUEO, 32767",
        "BLOQUEO_MIN, 1",
        "BLOQUEO_MIN, 4",
        "BLOQUEO_MIN, 61",
        "BLOQUEO_MIN, 999999999"
    })
    @DisplayName("Debe rechazar V4 cuando existe una configuracion previa incompatible")
    void debeRechazarConfiguracionPreviaInvalida(
        String clave,
        String valor
    ) throws SQLException {

        // V3 admite estos valores.

        actualizarParametro(
            clave,
            valor
        );

        assertEquals(
            valor,
            consultarParametro(clave)
        );

        assertThrows(
            FlywayException.class,
            () -> configurarFlyway("4").migrate()
        );

        assertAll(
            () -> assertEquals(
                "3",
                obtenerVersionActual()
            ),
            () -> assertEquals(
                valor,
                consultarParametro(clave)
            ),
            () -> assertEquals(
                0,
                contarMigracionesV4Exitosas()
            )
        );
    }

    @ParameterizedTest
    @CsvSource({
        "INTENTOS_BLOQUEO",
        "BLOQUEO_MIN"
    })
    @DisplayName("Debe rechazar V4 si falta un parametro obligatorio")
    void debeRechazarParametroObligatorioInexistente(
        String clave
    ) throws SQLException {

        eliminarParametro(clave);

        assertFalse(
            existeParametro(clave)
        );

        assertThrows(
            FlywayException.class,
            () -> configurarFlyway("4").migrate()
        );

        assertAll(
            () -> assertEquals(
                "3",
                obtenerVersionActual()
            ),
            () -> assertFalse(
                existeParametro(clave)
            ),
            () -> assertEquals(
                0,
                contarMigracionesV4Exitosas()
            )
        );
    }

    @Test
    @DisplayName("Debe conservar la restriccion anterior si V4 falla")
    void debeConservarRestriccionAnterior()
            throws SQLException {

        actualizarParametro(P09, "100");

        assertThrows(
            FlywayException.class,
            () -> configurarFlyway("4").migrate()
        );

        // V3 admite 100 y 200 intentos.

        actualizarParametro(P09, "200");

        assertEquals(
            "200",
            consultarParametro(P09)
        );

        // V3 tampoco admite cero intentos.

        SQLException exception =
            assertThrows(
                SQLException.class,
                () -> actualizarParametro(
                    P09,
                    "0"
                )
            );

        assertEquals(
            "23514",
            exception.getSQLState()
        );

        assertEquals(
            "200",
            consultarParametro(P09)
        );
    }

    @Test
    @DisplayName("Debe permitir migrar despues de corregir una configuracion incompatible")
    void debePermitirMigrarDespuesDeCorregir()
            throws SQLException {

        actualizarParametro(P09, "100");

        assertThrows(
            FlywayException.class,
            () -> configurarFlyway("4").migrate()
        );

        actualizarParametro(P09, "5");

        ejecutarMigracionV4();

        assertAll(
            () -> assertEquals(
                "4",
                obtenerVersionActual()
            ),
            () -> assertEquals(
                "5",
                consultarParametro(P09)
            ),
            () -> assertEquals(
                1,
                contarMigracionesV4Exitosas()
            )
        );
    }

    // Independencia de otros parametros

    @Test
    @DisplayName("No debe restringir parametros generales")
    void noDebeRestringirParametrosGenerales()
            throws SQLException {

        ejecutarMigracionV4();

        String clave =
            "PARAMETRO_GENERAL_V4";

        try (
            Connection connection = conexion();
            var statement = connection.prepareStatement("""
                INSERT INTO parametro_sistema (
                    clave,
                    valor,
                    descripcion,
                    actualizado_en
                )
                VALUES (?, ?, ?, CURRENT_TIMESTAMP)
                """)
        ) {

            statement.setString(1, clave);

            statement.setString(
                2,
                "99999999999999999999"
            );

            statement.setString(
                3,
                "Parametro general de prueba"
            );

            assertEquals(
                1,
                statement.executeUpdate()
            );
        }

        assertEquals(
            "99999999999999999999",
            consultarParametro(clave)
        );

        actualizarParametro(
            clave,
            null
        );

        assertNull(
            consultarParametro(clave)
        );
    }

    // Historial e idempotencia de Flyway

    @Test
    @DisplayName("Debe registrar V4 una sola vez")
    void debeRegistrarV4UnaSolaVez()
            throws SQLException {

        ejecutarMigracionV4();

        var resultado =
            configurarFlyway("4").migrate();

        assertAll(
            () -> assertEquals(
                0,
                resultado.migrationsExecuted
            ),
            () -> assertEquals(
                1,
                contarMigracionesV4Exitosas()
            ),
            () -> assertEquals(
                "4",
                obtenerVersionActual()
            )
        );
    }

    @Test
    @DisplayName("Debe validar el historial completo de migraciones hasta V4")
    void debeValidarHistorialMigraciones() {

        ejecutarMigracionV4();

        assertDoesNotThrow(
            () -> configurarFlyway("4").validate()
        );
    }

    // Metodos auxiliares

    private static Flyway configurarFlyway(
        String version
    ) {

        return Flyway.configure()
            .dataSource(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword()
            )
            .locations("classpath:db/migration")
            .target(version)
            .cleanDisabled(false)
            .load();
    }

    private void ejecutarMigracionV4() {

        var resultado =
            configurarFlyway("4").migrate();

        assertEquals(
            1,
            resultado.migrationsExecuted
        );
    }

    private String obtenerVersionActual() {

        var migracion =
            configurarFlyway("4")
                .info()
                .current();

        assertNotNull(migracion);

        return migracion
            .getVersion()
            .getVersion();
    }

    private Connection conexion()
            throws SQLException {

        return DriverManager.getConnection(
            postgres.getJdbcUrl(),
            postgres.getUsername(),
            postgres.getPassword()
        );
    }

    private String consultarParametro(
        String clave
    ) throws SQLException {

        try (
            Connection connection = conexion();
            var statement = connection.prepareStatement("""
                SELECT valor
                FROM parametro_sistema
                WHERE clave = ?
                """)
        ) {

            statement.setString(1, clave);

            try (
                var resultado = statement.executeQuery()
            ) {

                assertTrue(
                    resultado.next(),
                    "El parametro debe existir"
                );

                return resultado.getString("valor");
            }
        }
    }

    private void actualizarParametro(
        String clave,
        String valor
    ) throws SQLException {

        try (
            Connection connection = conexion();
            var statement = connection.prepareStatement("""
                UPDATE parametro_sistema
                SET valor = ?
                WHERE clave = ?
                """)
        ) {

            statement.setString(1, valor);
            statement.setString(2, clave);

            assertEquals(
                1,
                statement.executeUpdate()
            );
        }
    }

    private void eliminarParametro(
        String clave
    ) throws SQLException {

        try (
            Connection connection = conexion();
            var statement = connection.prepareStatement("""
                DELETE FROM parametro_sistema
                WHERE clave = ?
                """)
        ) {

            statement.setString(1, clave);

            assertEquals(
                1,
                statement.executeUpdate()
            );
        }
    }

    private boolean existeParametro(
        String clave
    ) throws SQLException {

        try (
            Connection connection = conexion();
            var statement = connection.prepareStatement("""
                SELECT 1
                FROM parametro_sistema
                WHERE clave = ?
                """)
        ) {

            statement.setString(1, clave);

            try (
                var resultado = statement.executeQuery()
            ) {

                return resultado.next();
            }
        }
    }

    private int contarMigracionesV4Exitosas()
            throws SQLException {

        try (
            Connection connection = conexion();
            var statement = connection.createStatement();
            var resultado = statement.executeQuery("""
                SELECT COUNT(*)
                FROM flyway_schema_history
                WHERE version = '4'
                  AND success = TRUE
                """)
        ) {

            assertTrue(resultado.next());

            return resultado.getInt(1);
        }
    }
}
