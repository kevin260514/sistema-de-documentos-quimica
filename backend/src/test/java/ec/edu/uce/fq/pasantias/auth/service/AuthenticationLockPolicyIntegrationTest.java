
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;

@Transactional(
    propagation = Propagation.NOT_SUPPORTED
)
class AuthenticationLockPolicyIntegrationTest
        extends JpaIntegrationTestSupport {

    @Autowired
    private AuthenticationLockPolicy lockPolicy;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void configurarTransacciones() {

        transactionTemplate =
            new TransactionTemplate(
                transactionManager
            );

        transactionTemplate.setPropagationBehavior(
            TransactionTemplate.PROPAGATION_REQUIRES_NEW
        );

        transactionTemplate.setTimeout(15);
    }

    // =====================================================
    // CONTRATO TRANSACCIONAL
    // =====================================================

    @Test
    @DisplayName("Debe rechazar la politica cuando no existe una transaccion activa")
    void debeRechazarAusenciaDeTransaccion() {

        assertFalse(
            TransactionSynchronizationManager
                .isActualTransactionActive()
        );

        assertThrows(
            IllegalTransactionStateException.class,
            () -> lockPolicy.aplicar()
        );
    }

    @Test
    @DisplayName("Debe aplicar la politica dentro de una transaccion activa")
    void debeAplicarPoliticaEnTransaccionActiva() {

        transactionTemplate.executeWithoutResult(
            estado -> {

                assertTrue(
                    TransactionSynchronizationManager
                        .isActualTransactionActive()
                );

                assertDoesNotThrow(
                    () -> lockPolicy.aplicar()
                );

                assertEquals(
                    5000,
                    consultarTimeoutJdbc()
                );
            }
        );
    }

    // =====================================================
    // CONFIGURACION REAL DE POSTGRESQL
    // =====================================================

    @Test
    @DisplayName("Debe establecer el lock_timeout real en cinco segundos")
    void debeEstablecerTimeoutReal() {

        transactionTemplate.executeWithoutResult(
            estado -> {

                establecerTimeoutLocal("0");

                assertEquals(
                    0,
                    consultarTimeoutJdbc()
                );

                lockPolicy.aplicar();

                assertEquals(
                    AuthenticationLockPolicy.LOCK_TIMEOUT_MS,
                    consultarTimeoutJdbc()
                );
            }
        );
    }

    @Test
    @DisplayName("Debe reemplazar una configuracion local anterior")
    void debeReemplazarConfiguracionAnterior() {

        transactionTemplate.executeWithoutResult(
            estado -> {

                establecerTimeoutLocal("2000ms");

                assertEquals(
                    2000,
                    consultarTimeoutJdbc()
                );

                lockPolicy.aplicar();

                assertEquals(
                    5000,
                    consultarTimeoutJdbc()
                );
            }
        );
    }

    @Test
    @DisplayName("Debe permitir aplicar la politica varias veces")
    void debePermitirAplicacionesRepetidas() {

        transactionTemplate.executeWithoutResult(
            estado -> {

                lockPolicy.aplicar();

                assertEquals(
                    5000,
                    consultarTimeoutJdbc()
                );

                lockPolicy.aplicar();

                assertEquals(
                    5000,
                    consultarTimeoutJdbc()
                );
            }
        );
    }

    // =====================================================
    // INTEGRACION ENTRE JDBC Y JPA
    // =====================================================

    @Test
    @DisplayName("JDBC y JPA deben utilizar la misma conexion de PostgreSQL")
    void debeCompartirConexionEntreJdbcYJpa() {

        transactionTemplate.executeWithoutResult(
            estado -> {

                Integer pidJdbc =
                    jdbcTemplate.queryForObject(
                        "SELECT pg_backend_pid()",
                        Integer.class
                    );

                Number pidJpa =
                    (Number) entityManager
                        .createNativeQuery(
                            "SELECT pg_backend_pid()"
                        )
                        .getSingleResult();

                assertNotNull(pidJdbc);

                assertEquals(
                    pidJdbc.intValue(),
                    pidJpa.intValue()
                );
            }
        );
    }

    @Test
    @DisplayName("JPA debe observar la configuracion aplicada mediante JDBC")
    void debeCompartirConfiguracionEntreJdbcYJpa() {

        transactionTemplate.executeWithoutResult(
            estado -> {

                establecerTimeoutLocal("0");

                assertEquals(
                    0,
                    consultarTimeoutJpa()
                );

                lockPolicy.aplicar();

                assertAll(
                    () -> assertEquals(
                        5000,
                        consultarTimeoutJdbc()
                    ),
                    () -> assertEquals(
                        5000,
                        consultarTimeoutJpa()
                    )
                );
            }
        );
    }

    @Test
    @DisplayName("JDBC debe observar los cambios locales realizados mediante JPA")
    void debeCompartirCambiosDesdeJpa() {

        transactionTemplate.executeWithoutResult(
            estado -> {

                entityManager.createNativeQuery("""
                    SELECT set_config(
                        'lock_timeout',
                        '2000ms',
                        true
                    )
                    """)
                    .getSingleResult();

                assertEquals(
                    2000,
                    consultarTimeoutJdbc()
                );

                lockPolicy.aplicar();

                assertEquals(
                    5000,
                    consultarTimeoutJpa()
                );
            }
        );
    }

    // =====================================================
    // RESTAURACION DESPUES DE COMMIT
    // =====================================================

    @Test
    @DisplayName("Debe restaurar la configuracion original despues de commit")
    void debeRestaurarConfiguracionTrasCommit() {

        int timeoutOriginal =
            consultarTimeoutJdbc();

        transactionTemplate.executeWithoutResult(
            estado -> {

                lockPolicy.aplicar();

                assertEquals(
                    5000,
                    consultarTimeoutJdbc()
                );
            }
        );

        assertEquals(
            timeoutOriginal,
            consultarTimeoutJdbc()
        );
    }

    // =====================================================
    // RESTAURACION DESPUES DE ROLLBACK
    // =====================================================

    @Test
    @DisplayName("Debe restaurar la configuracion original despues de rollback")
    void debeRestaurarConfiguracionTrasRollback() {

        int timeoutOriginal =
            consultarTimeoutJdbc();

        transactionTemplate.executeWithoutResult(
            estado -> {

                lockPolicy.aplicar();

                assertEquals(
                    5000,
                    consultarTimeoutJdbc()
                );

                estado.setRollbackOnly();
            }
        );

        assertEquals(
            timeoutOriginal,
            consultarTimeoutJdbc()
        );
    }

    @Test
    @DisplayName("Debe restaurar la configuracion cuando ocurre una excepcion")
    void debeRestaurarConfiguracionTrasExcepcion() {

        int timeoutOriginal =
            consultarTimeoutJdbc();

        IllegalStateException error =
            new IllegalStateException(
                "Error transaccional de prueba"
            );

        IllegalStateException resultado =
            assertThrows(
                IllegalStateException.class,
                () -> transactionTemplate
                    .executeWithoutResult(
                        estado -> {

                            lockPolicy.aplicar();

                            assertEquals(
                                5000,
                                consultarTimeoutJdbc()
                            );

                            throw error;
                        }
                    )
            );

        assertSame(error, resultado);

        assertEquals(
            timeoutOriginal,
            consultarTimeoutJdbc()
        );
    }

    // =====================================================
    // AISLAMIENTO ENTRE TRANSACCIONES
    // =====================================================

    @Test
    @DisplayName("Una transaccion independiente no debe heredar el timeout local")
    void noDebeHeredarTimeoutEntreTransacciones() {

        int timeoutOriginal =
            consultarTimeoutJdbc();

        transactionTemplate.executeWithoutResult(
            estadoExterior -> {

                lockPolicy.aplicar();

                assertEquals(
                    5000,
                    consultarTimeoutJdbc()
                );

                transactionTemplate.executeWithoutResult(
                    estadoInterior -> {

                        assertEquals(
                            timeoutOriginal,
                            consultarTimeoutJdbc()
                        );
                    }
                );

                assertEquals(
                    5000,
                    consultarTimeoutJdbc()
                );
            }
        );

        assertEquals(
            timeoutOriginal,
            consultarTimeoutJdbc()
        );
    }

    @Test
    @DisplayName("Debe conservar el timeout de la transaccion exterior")
    void debeConservarConfiguracionExterior() {

        transactionTemplate.executeWithoutResult(
            estadoExterior -> {

                establecerTimeoutLocal("2000ms");

                assertEquals(
                    2000,
                    consultarTimeoutJdbc()
                );

                transactionTemplate.executeWithoutResult(
                    estadoInterior -> {

                        lockPolicy.aplicar();

                        assertEquals(
                            5000,
                            consultarTimeoutJdbc()
                        );
                    }
                );

                assertEquals(
                    2000,
                    consultarTimeoutJdbc()
                );
            }
        );
    }

    // =====================================================
    // METODOS AUXILIARES
    // =====================================================

    private int consultarTimeoutJdbc() {

        Integer timeout =
            jdbcTemplate.queryForObject(
                """
                SELECT setting::integer
                FROM pg_settings
                WHERE name = 'lock_timeout'
                """,
                Integer.class
            );

        assertNotNull(timeout);

        return timeout;
    }

    private int consultarTimeoutJpa() {

        Number timeout =
            (Number) entityManager
                .createNativeQuery("""
                    SELECT setting::integer
                    FROM pg_settings
                    WHERE name = 'lock_timeout'
                    """)
                .getSingleResult();

        return timeout.intValue();
    }

    private void establecerTimeoutLocal(
        String valor
    ) {

        jdbcTemplate.queryForObject(
            """
            SELECT set_config(
                'lock_timeout',
                ?,
                true
            )
            """,
            String.class,
            valor
        );
    }
}
