
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidCredentialsException;
import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.time.Instant;
import java.util.UUID;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@Transactional(
    propagation = Propagation.NOT_SUPPORTED
)
class AuthenticationLockTimeoutIntegrationTest
        extends JpaIntegrationTestSupport {

    private static final String CORREO =
        "auth-timeout@example.com";

    private static final String PASSWORD =
        "Password-de-prueba-2026";

    private static final String PASSWORD_INCORRECTO =
        "Password-incorrecto-2026";

    private static final String SQLSTATE_LOCK_TIMEOUT =
        "55P03";

    @Autowired
    private AuthenticationService authenticationService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    private ExecutorService executorService;

    private UUID usuarioId;

    @BeforeEach
    void prepararEscenario() {

        transactionTemplate =
            new TransactionTemplate(
                transactionManager
            );

        transactionTemplate.setPropagationBehavior(
            TransactionTemplate.PROPAGATION_REQUIRES_NEW
        );

        transactionTemplate.setTimeout(45);

        executorService =
            Executors.newFixedThreadPool(2);

        String passwordHash =
            passwordEncoder.encode(PASSWORD);

        usuarioId = transactionTemplate.execute(
            estado -> {

                Usuario usuario = new Usuario(
                    "0000000091",
                    "Usuario",
                    "Timeout",
                    CORREO,
                    passwordHash,
                    Instant.now()
                );

                usuario.asignarRol(
                    Rol.ESTUDIANTE
                );

                return usuarioRepository
                    .saveAndFlush(usuario)
                    .getId();
            }
        );

        assertNotNull(usuarioId);
    }

    @AfterEach
    void limpiarEscenario()
            throws InterruptedException {

        if (executorService != null) {

            executorService.shutdownNow();

            assertTrue(
                executorService.awaitTermination(
                    30,
                    TimeUnit.SECONDS
                ),
                "Las tareas concurrentes deben finalizar"
            );
        }

        if (usuarioId != null) {

            transactionTemplate.executeWithoutResult(
                estado -> {

                    usuarioRepository.deleteById(
                        usuarioId
                    );

                    usuarioRepository.flush();
                }
            );
        }
    }

    // =====================================================
    // TIMEOUT REAL DE POSTGRESQL
    // =====================================================

    @Test
    @Timeout(40)
    @DisplayName("Debe finalizar la autenticacion cuando se supera el lock_timeout")
    void debeFinalizarAlSuperarTimeout()
            throws Exception {

        ResultadoTimeout resultado =
            provocarTimeout(PASSWORD);

        assertAll(
            () -> assertTrue(
                contieneSqlState(
                    resultado.error(),
                    SQLSTATE_LOCK_TIMEOUT
                ),
                "PostgreSQL debe devolver SQLState 55P03"
            ),
            () -> assertFalse(
                resultado.error()
                    instanceof InvalidCredentialsException
            ),
            () -> assertTrue(
                resultado.duracionMs() >= 4000,
                "El timeout no debe producirse prematuramente"
            ),
            () -> assertTrue(
                resultado.duracionMs() < 15000,
                "La espera no debe alcanzar el timeout transaccional"
            )
        );
    }

    // =====================================================
    // CONSERVACION DEL ESTADO DEL USUARIO
    // =====================================================

    @Test
    @Timeout(40)
    @DisplayName("Un timeout con contrasena incorrecta no debe incrementar intentos")
    void noDebeIncrementarIntentosAnteTimeout()
            throws Exception {

        EstadoUsuario anterior =
            consultarEstadoUsuario();

        ResultadoTimeout resultado =
            provocarTimeout(
                PASSWORD_INCORRECTO
            );

        assertTrue(
            contieneSqlState(
                resultado.error(),
                SQLSTATE_LOCK_TIMEOUT
            )
        );

        EstadoUsuario posterior =
            consultarEstadoUsuario();

        assertEquals(
            anterior,
            posterior
        );
    }

    @Test
    @Timeout(40)
    @DisplayName("Un timeout con contrasena correcta no debe registrar un acceso")
    void noDebeRegistrarAccesoAnteTimeout()
            throws Exception {

        EstadoUsuario anterior =
            consultarEstadoUsuario();

        ResultadoTimeout resultado =
            provocarTimeout(PASSWORD);

        assertTrue(
            contieneSqlState(
                resultado.error(),
                SQLSTATE_LOCK_TIMEOUT
            )
        );

        EstadoUsuario posterior =
            consultarEstadoUsuario();

        assertAll(
            () -> assertEquals(
                anterior,
                posterior
            ),
            () -> assertNull(
                posterior.ultimoAcceso()
            )
        );
    }

    @Test
    @Timeout(40)
    @DisplayName("Debe conservar los intentos acumulados antes del timeout")
    void debeConservarIntentosAcumulados()
            throws Exception {

        transactionTemplate.executeWithoutResult(
            estado -> {

                Usuario usuario =
                    usuarioRepository
                        .findByIdForUpdate(usuarioId)
                        .orElseThrow();

                usuario.registrarIntentoFallido();
                usuario.registrarIntentoFallido();

                usuarioRepository.flush();
            }
        );

        EstadoUsuario anterior =
            consultarEstadoUsuario();

        assertEquals(
            2,
            anterior.intentosFallidos()
        );

        ResultadoTimeout resultado =
            provocarTimeout(
                PASSWORD_INCORRECTO
            );

        assertTrue(
            contieneSqlState(
                resultado.error(),
                SQLSTATE_LOCK_TIMEOUT
            )
        );

        EstadoUsuario posterior =
            consultarEstadoUsuario();

        assertAll(
            () -> assertEquals(
                anterior,
                posterior
            ),
            () -> assertEquals(
                2,
                posterior.intentosFallidos()
            )
        );
    }

    // =====================================================
    // RECUPERACION DESPUES DEL TIMEOUT
    // =====================================================

    @Test
    @Timeout(40)
    @DisplayName("Debe permitir autenticarse despues de liberar el bloqueo")
    void debePermitirAutenticacionPosterior()
            throws Exception {

        ResultadoTimeout resultado =
            provocarTimeout(PASSWORD);

        assertTrue(
            contieneSqlState(
                resultado.error(),
                SQLSTATE_LOCK_TIMEOUT
            )
        );

        AuthResult authResult =
            authenticationService.autenticar(
                crearCredenciales(PASSWORD)
            );

        EstadoUsuario posterior =
            consultarEstadoUsuario();

        assertAll(
            () -> assertEquals(
                usuarioId,
                authResult.usuarioId()
            ),
            () -> assertEquals(
                0,
                posterior.intentosFallidos()
            ),
            () -> assertNotNull(
                posterior.ultimoAcceso()
            ),
            () -> assertNull(
                posterior.bloqueadoHasta()
            )
        );
    }

    @Test
    @Timeout(40)
    @DisplayName("Debe contabilizar normalmente los intentos posteriores al timeout")
    void debeContabilizarIntentosPosteriores()
            throws Exception {

        ResultadoTimeout resultado =
            provocarTimeout(
                PASSWORD_INCORRECTO
            );

        assertTrue(
            contieneSqlState(
                resultado.error(),
                SQLSTATE_LOCK_TIMEOUT
            )
        );

        assertEquals(
            0,
            consultarEstadoUsuario()
                .intentosFallidos()
        );

        assertThrows(
            InvalidCredentialsException.class,
            () -> authenticationService.autenticar(
                crearCredenciales(
                    PASSWORD_INCORRECTO
                )
            )
        );

        EstadoUsuario posterior =
            consultarEstadoUsuario();

        assertAll(
            () -> assertEquals(
                1,
                posterior.intentosFallidos()
            ),
            () -> assertNull(
                posterior.bloqueadoHasta()
            ),
            () -> assertNull(
                posterior.ultimoAcceso()
            )
        );
    }

    // =====================================================
    // METODOS AUXILIARES
    // =====================================================

    private ResultadoTimeout provocarTimeout(
        String password
    ) throws Exception {

        CountDownLatch bloqueoAdquirido =
            new CountDownLatch(1);

        CountDownLatch liberarBloqueo =
            new CountDownLatch(1);

        Future<?> tareaBloqueo =
            executorService.submit(
                () -> transactionTemplate
                    .executeWithoutResult(
                        estado -> {

                            usuarioRepository
                                .findByIdForUpdate(usuarioId)
                                .orElseThrow();

                            bloqueoAdquirido.countDown();

                            esperarLatch(
                                liberarBloqueo,
                                30
                            );
                        }
                    )
            );

        Future<AuthResult> tareaAutenticacion =
            null;

        try {

            assertTrue(
                bloqueoAdquirido.await(
                    10,
                    TimeUnit.SECONDS
                ),
                "La primera transaccion debe adquirir el bloqueo"
            );

            long inicio =
                System.nanoTime();

            tareaAutenticacion =
                executorService.submit(
                    () -> authenticationService
                        .autenticar(
                            crearCredenciales(password)
                        )
                );

            Future<AuthResult> tarea =
                tareaAutenticacion;

            ExecutionException exception =
                assertThrows(
                    ExecutionException.class,
                    () -> tarea.get(
                        20,
                        TimeUnit.SECONDS
                    )
                );

            long duracionMs =
                TimeUnit.NANOSECONDS.toMillis(
                    System.nanoTime() - inicio
                );

            Throwable error =
                exception.getCause();

            assertNotNull(error);

            return new ResultadoTimeout(
                error,
                duracionMs
            );

        } finally {

            liberarBloqueo.countDown();

            try {

                tareaBloqueo.get(
                    10,
                    TimeUnit.SECONDS
                );

            } finally {

                if (tareaAutenticacion != null
                        && !tareaAutenticacion.isDone()) {

                    tareaAutenticacion.cancel(true);
                }
            }
        }
    }

    private void esperarLatch(
        CountDownLatch latch,
        long segundos
    ) {

        try {

            boolean completado =
                latch.await(
                    segundos,
                    TimeUnit.SECONDS
                );

            if (!completado) {

                throw new IllegalStateException(
                    "Tiempo de sincronizacion superado"
                );
            }

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                "Tarea concurrente interrumpida",
                exception
            );
        }
    }

    private AuthCredentials crearCredenciales(
        String password
    ) {

        return new AuthCredentials(
            CORREO,
            password
        );
    }

    private EstadoUsuario consultarEstadoUsuario() {

        EstadoUsuario estadoUsuario =
            transactionTemplate.execute(
                estado -> {

                    Usuario usuario =
                        usuarioRepository.findById(
                            usuarioId
                        ).orElseThrow();

                    return new EstadoUsuario(
                        usuario.getIntentosFallidos(),
                        usuario.getBloqueadoHasta(),
                        usuario.getUltimoAcceso(),
                        usuario.isActivo(),
                        usuario.isDebeCambiarPassword(),
                        usuario.getPasswordHash()
                    );
                }
            );

        return assertNotNullEstado(
            estadoUsuario
        );
    }

    private EstadoUsuario assertNotNullEstado(
        EstadoUsuario estado
    ) {

        assertNotNull(estado);

        return estado;
    }

    private boolean contieneSqlState(
        Throwable error,
        String sqlState
    ) {

        Throwable actual = error;

        while (actual != null) {

            if (actual instanceof SQLException sqlException) {

                SQLException siguiente =
                    sqlException;

                while (siguiente != null) {

                    if (sqlState.equals(
                            siguiente.getSQLState())) {

                        return true;
                    }

                    siguiente =
                        siguiente.getNextException();
                }
            }

            actual = actual.getCause();
        }

        return false;
    }

    // =====================================================
    // MODELOS INTERNOS DE PRUEBA
    // =====================================================

    private record ResultadoTimeout(
        Throwable error,
        long duracionMs
    ) {}

    private record EstadoUsuario(
        int intentosFallidos,
        Instant bloqueadoHasta,
        Instant ultimoAcceso,
        boolean activo,
        boolean debeCambiarPassword,
        String passwordHash
    ) {

        @Override
        public String toString() {

            return "EstadoUsuario[REDACTED]";
        }
    }
}
