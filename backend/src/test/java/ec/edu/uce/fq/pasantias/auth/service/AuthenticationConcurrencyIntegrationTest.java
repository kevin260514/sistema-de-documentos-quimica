
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidCredentialsException;
import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthParameters;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationStatus;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AuthenticationConcurrencyIntegrationTest
        extends JpaIntegrationTestSupport {

    private static final String CORREO =
        "auth-concurrency@example.com";

    private static final String CORREO_SECUNDARIO =
        "auth-concurrency-secondary@example.com";

    private static final String PASSWORD =
        "Password-concurrencia-2026";

    private static final String PASSWORD_INCORRECTO =
        "Password-incorrecto-2026";

    private static final int TIMEOUT_SEGUNDOS = 120;

    private static final int MAXIMO_HILOS = 8;

    @Autowired
    private AuthenticationService authenticationService;

    @Autowired
    private AuthenticationTransactionService
        transactionService;

    @Autowired
    private AuthParameterService authParameterService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private Clock clock;

    private TransactionTemplate transactionTemplate;

    private ExecutorService executorService;

    private AuthParameters parametros;

    private UUID usuarioId;

    private UUID usuarioSecundarioId;

    @BeforeEach
    void prepararPrueba() {

        transactionTemplate =
            new TransactionTemplate(transactionManager);

        transactionTemplate.setTimeout(
            TIMEOUT_SEGUNDOS
        );

        executorService =
            Executors.newFixedThreadPool(MAXIMO_HILOS);

        parametros =
            authParameterService.obtenerParametros();

        usuarioId = crearUsuario(
            "0000000096",
            CORREO
        );
    }

    @AfterEach
    void limpiarPrueba() throws InterruptedException {

        if (executorService != null) {

            executorService.shutdownNow();

            assertTrue(
                executorService.awaitTermination(
                    TIMEOUT_SEGUNDOS,
                    TimeUnit.SECONDS
                ),
                "Los hilos de prueba no finalizaron"
            );
        }

        transactionTemplate.executeWithoutResult(
            status -> {

                if (usuarioId != null) {

                    usuarioRepository.deleteById(
                        usuarioId
                    );
                }

                if (usuarioSecundarioId != null) {

                    usuarioRepository.deleteById(
                        usuarioSecundarioId
                    );
                }

                usuarioRepository.flush();
            }
        );
    }

    @Test
    @DisplayName("No debe perder intentos fallidos concurrentes")
    void noDebePerderIntentosConcurrentes()
            throws Exception {

        assumeTrue(
            parametros.intentosBloqueo() >= 3,
            "La prueba requiere un umbral minimo de 3"
        );

        int cantidad = Math.min(
            4,
            parametros.intentosBloqueo() - 1
        );

        List<AuthenticationStatus> resultados =
            ejecutarConcurrentemente(
                cantidad,
                () -> transactionService.autenticar(
                    credencialesIncorrectas()
                ).getStatus()
            );

        assertTrue(
            resultados.stream().allMatch(
                estado -> estado ==
                    AuthenticationStatus.INVALID_CREDENTIALS
            )
        );

        EstadoUsuario estado =
            consultarEstadoUsuario(usuarioId);

        assertAll(
            () -> assertEquals(
                cantidad,
                estado.intentosFallidos()
            ),
            () -> assertNull(
                estado.bloqueadoHasta()
            ),
            () -> assertNull(
                estado.ultimoAcceso()
            )
        );
    }

    @Test
    @DisplayName("Debe generar un unico bloqueo al alcanzar el umbral")
    void debeGenerarUnicoBloqueo()
            throws Exception {

        prepararUsuarioCercaDelUmbral();

        List<AuthenticationStatus> resultados =
            ejecutarConcurrentemente(
                MAXIMO_HILOS,
                () -> transactionService.autenticar(
                    credencialesIncorrectas()
                ).getStatus()
            );

        long nuevosBloqueos =
            resultados.stream()
                .filter(
                    estado -> estado ==
                        AuthenticationStatus.ACCOUNT_NEWLY_LOCKED
                )
                .count();

        long rechazosPorBloqueo =
            resultados.stream()
                .filter(
                    estado -> estado ==
                        AuthenticationStatus.ACCOUNT_LOCKED
                )
                .count();

        EstadoUsuario estado =
            consultarEstadoUsuario(usuarioId);

        assertAll(
            () -> assertEquals(
                1,
                nuevosBloqueos
            ),
            () -> assertEquals(
                MAXIMO_HILOS - 1,
                rechazosPorBloqueo
            ),
            () -> assertEquals(
                parametros.intentosBloqueo(),
                estado.intentosFallidos()
            ),
            () -> assertNotNull(
                estado.bloqueadoHasta()
            ),
            () -> assertTrue(
                estado.bloqueadoHasta()
                    .isAfter(clock.instant())
            )
        );
    }

    @Test
    @DisplayName("Debe persistir los intentos aunque todas las solicitudes sean rechazadas")
    void debePersistirIntentosConExcepciones()
            throws Exception {

        prepararUsuarioCercaDelUmbral();

        List<Boolean> resultados =
            ejecutarConcurrentemente(
                MAXIMO_HILOS,
                () -> {

                    comprobarRechazo(
                        credencialesIncorrectas()
                    );

                    return true;
                }
            );

        assertTrue(
            resultados.stream()
                .allMatch(Boolean::booleanValue)
        );

        EstadoUsuario estado =
            consultarEstadoUsuario(usuarioId);

        assertAll(
            () -> assertEquals(
                parametros.intentosBloqueo(),
                estado.intentosFallidos()
            ),
            () -> assertNotNull(
                estado.bloqueadoHasta()
            ),
            () -> assertNull(
                estado.ultimoAcceso()
            )
        );
    }

    @Test
    @DisplayName("No debe extender un bloqueo ante solicitudes concurrentes")
    void noDebeExtenderBloqueoConcurrente()
            throws Exception {

        establecerBloqueoVigente();

        EstadoUsuario antes =
            consultarEstadoUsuario(usuarioId);

        List<AuthenticationStatus> resultados =
            ejecutarConcurrentemente(
                MAXIMO_HILOS,
                () -> transactionService.autenticar(
                    credencialesIncorrectas()
                ).getStatus()
            );

        assertTrue(
            resultados.stream().allMatch(
                estado -> estado ==
                    AuthenticationStatus.ACCOUNT_LOCKED
            )
        );

        assertEquals(
            antes,
            consultarEstadoUsuario(usuarioId)
        );
    }

    @Test
    @DisplayName("Debe rechazar accesos correctos concurrentes durante un bloqueo")
    void debeRechazarAccesosDuranteBloqueo()
            throws Exception {

        establecerBloqueoVigente();

        EstadoUsuario antes =
            consultarEstadoUsuario(usuarioId);

        List<Boolean> resultados =
            ejecutarConcurrentemente(
                MAXIMO_HILOS,
                () -> {

                    comprobarRechazo(
                        credencialesCorrectas()
                    );

                    return true;
                }
            );

        assertTrue(
            resultados.stream()
                .allMatch(Boolean::booleanValue)
        );

        assertEquals(
            antes,
            consultarEstadoUsuario(usuarioId)
        );
    }

    @Test
    @DisplayName("Debe gestionar accesos exitosos concurrentes")
    void debeGestionarAccesosExitososConcurrentes()
            throws Exception {

        modificarUsuario(usuario -> {

            usuario.registrarIntentoFallido();
        });

        List<AuthResult> resultados =
            ejecutarConcurrentemente(
                4,
                () -> authenticationService.autenticar(
                    credencialesCorrectas()
                )
            );

        assertEquals(
            4,
            resultados.size()
        );

        assertTrue(
            resultados.stream().allMatch(
                resultado -> usuarioId.equals(
                    resultado.usuarioId()
                )
            )
        );

        EstadoUsuario estado =
            consultarEstadoUsuario(usuarioId);

        assertAll(
            () -> assertEquals(
                0,
                estado.intentosFallidos()
            ),
            () -> assertNull(
                estado.bloqueadoHasta()
            ),
            () -> assertNotNull(
                estado.ultimoAcceso()
            )
        );
    }

    @Test
    @DisplayName("Debe permitir autenticar otro usuario mientras una fila esta bloqueada")
    void debePermitirAccesoOtroUsuario()
            throws Exception {

        usuarioSecundarioId = crearUsuario(
            "0000000097",
            CORREO_SECUNDARIO
        );

        CountDownLatch bloqueoAdquirido =
            new CountDownLatch(1);

        CountDownLatch liberarBloqueo =
            new CountDownLatch(1);

        Future<?> primeraOperacion =
            executorService.submit(
                () -> transactionTemplate
                    .executeWithoutResult(status -> {

                        usuarioRepository
                            .findByIdForUpdate(usuarioId)
                            .orElseThrow();

                        bloqueoAdquirido.countDown();

                        esperarEvento(liberarBloqueo);
                    })
            );

        try {

            esperarEvento(bloqueoAdquirido);

            Future<AuthResult> segundaOperacion =
                executorService.submit(
                    () -> authenticationService.autenticar(
                        new AuthCredentials(
                            CORREO_SECUNDARIO,
                            PASSWORD
                        )
                    )
                );

            AuthResult resultado =
                segundaOperacion.get(
                    30,
                    TimeUnit.SECONDS
                );

            assertEquals(
                usuarioSecundarioId,
                resultado.usuarioId()
            );

            assertFalse(
                primeraOperacion.isDone(),
                "La primera fila debe continuar bloqueada"
            );

        } finally {

            liberarBloqueo.countDown();
        }

        primeraOperacion.get(
            TIMEOUT_SEGUNDOS,
            TimeUnit.SECONDS
        );

        EstadoUsuario estadoSecundario =
            consultarEstadoUsuario(
                usuarioSecundarioId
            );

        assertNotNull(
            estadoSecundario.ultimoAcceso()
        );
    }

    // Metodos auxiliares

    private UUID crearUsuario(
        String cedula,
        String correo
    ) {

        return Objects.requireNonNull(
            transactionTemplate.execute(status -> {

                Usuario usuario = new Usuario(
                    cedula,
                    "Usuario",
                    "Concurrencia",
                    correo,
                    passwordEncoder.encode(PASSWORD),
                    clock.instant()
                );

                usuario.asignarRol(
                    Rol.ESTUDIANTE
                );

                return usuarioRepository
                    .saveAndFlush(usuario)
                    .getId();
            })
        );
    }

    private void modificarUsuario(
        Consumer<Usuario> modificacion
    ) {

        transactionTemplate.executeWithoutResult(
            status -> {

                Usuario usuario =
                    usuarioRepository
                        .findByIdForUpdate(usuarioId)
                        .orElseThrow();

                modificacion.accept(usuario);
            }
        );
    }

    private void prepararUsuarioCercaDelUmbral() {

        modificarUsuario(usuario -> {

            for (int i = 0;
                    i < parametros.intentosBloqueo() - 1;
                    i++) {

                usuario.registrarIntentoFallido();
            }
        });
    }

    private void establecerBloqueoVigente() {

        modificarUsuario(usuario -> {

            for (int i = 0;
                    i < parametros.intentosBloqueo();
                    i++) {

                usuario.registrarIntentoFallido();
            }

            usuario.bloquearHasta(
                clock.instant().plusSeconds(600)
            );
        });
    }

    private AuthCredentials credencialesCorrectas() {

        return new AuthCredentials(
            CORREO,
            PASSWORD
        );
    }

    private AuthCredentials credencialesIncorrectas() {

        return new AuthCredentials(
            CORREO,
            PASSWORD_INCORRECTO
        );
    }

    private void comprobarRechazo(
        AuthCredentials credentials
    ) {

        InvalidCredentialsException exception =
            assertThrows(
                InvalidCredentialsException.class,
                () -> authenticationService
                    .autenticar(credentials)
            );

        assertEquals(
            "Credenciales invalidas",
            exception.getMessage()
        );
    }

    private <T> List<T> ejecutarConcurrentemente(
        int cantidad,
        Callable<T> operacion
    ) throws Exception {

        if (cantidad < 1 || cantidad > MAXIMO_HILOS) {

            throw new IllegalArgumentException(
                "Cantidad de solicitudes invalida"
            );
        }

        CountDownLatch solicitudesPreparadas =
            new CountDownLatch(cantidad);

        CountDownLatch iniciarSolicitudes =
            new CountDownLatch(1);

        List<Future<T>> solicitudes =
            new ArrayList<>();

        for (int i = 0; i < cantidad; i++) {

            Future<T> solicitud =
                executorService.submit(() -> {

                    solicitudesPreparadas.countDown();

                    esperarEvento(
                        iniciarSolicitudes
                    );

                    return operacion.call();
                });

            solicitudes.add(solicitud);
        }

        try {

            esperarEvento(
                solicitudesPreparadas
            );

        } finally {

            iniciarSolicitudes.countDown();
        }

        List<T> resultados =
            new ArrayList<>();

        for (Future<T> solicitud : solicitudes) {

            resultados.add(
                solicitud.get(
                    TIMEOUT_SEGUNDOS,
                    TimeUnit.SECONDS
                )
            );
        }

        return Collections.unmodifiableList(
            resultados
        );
    }

    private static void esperarEvento(
        CountDownLatch evento
    ) {

        try {

            if (!evento.await(
                    TIMEOUT_SEGUNDOS,
                    TimeUnit.SECONDS)) {

                throw new IllegalStateException(
                    "Tiempo de espera agotado"
                );
            }

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                "Ejecucion interrumpida",
                exception
            );
        }
    }

    private EstadoUsuario consultarEstadoUsuario(
        UUID id
    ) {

        return Objects.requireNonNull(
            transactionTemplate.execute(status -> {

                Usuario usuario =
                    usuarioRepository
                        .findById(id)
                        .orElseThrow();

                return new EstadoUsuario(
                    usuario.getIntentosFallidos(),
                    usuario.getBloqueadoHasta(),
                    usuario.getUltimoAcceso(),
                    usuario.isActivo()
                );
            })
        );
    }

    private record EstadoUsuario(
        int intentosFallidos,
        Instant bloqueadoHasta,
        Instant ultimoAcceso,
        boolean activo
    ) {
    }
}
