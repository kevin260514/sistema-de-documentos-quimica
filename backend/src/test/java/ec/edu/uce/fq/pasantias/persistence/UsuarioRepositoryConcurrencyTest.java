
package ec.edu.uce.fq.pasantias.persistence;

import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;

@Transactional(propagation = Propagation.NOT_SUPPORTED)
class UsuarioRepositoryConcurrencyTest
        extends JpaIntegrationTestSupport {

    private static final String CEDULA =
        "0000000099";

    private static final String CORREO =
        "concurrencia@example.com";

    private static final int TIMEOUT_SEGUNDOS = 15;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PlatformTransactionManager
        transactionManager;

    private TransactionTemplate transactionTemplate;

    private ExecutorService executorService;

    private UUID usuarioId;

    @BeforeEach
    void prepararPrueba() {

        transactionTemplate =
            new TransactionTemplate(transactionManager);

        transactionTemplate.setTimeout(
            TIMEOUT_SEGUNDOS
        );

        executorService =
            Executors.newFixedThreadPool(8);

        usuarioId = transactionTemplate.execute(
            status -> {

                Usuario usuario = new Usuario(
                    CEDULA,
                    "Usuario",
                    "Concurrencia",
                    CORREO,
                    "hash-ficticio-de-prueba",
                    Instant.now()
                );

                return usuarioRepository
                    .saveAndFlush(usuario)
                    .getId();
            }
        );

        assertNotNull(usuarioId);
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

        if (usuarioId != null) {

            transactionTemplate.executeWithoutResult(
                status -> {

                    usuarioRepository.deleteById(
                        usuarioId
                    );

                    usuarioRepository.flush();
                }
            );
        }
    }

    @Test
    @DisplayName("Debe recuperar un usuario por correo con bloqueo")
    void debeRecuperarUsuarioPorCorreoConBloqueo() {

        transactionTemplate.executeWithoutResult(
            status -> {

                Usuario usuario = usuarioRepository
                    .findByCorreoForUpdate(CORREO)
                    .orElseThrow();

                assertEquals(
                    usuarioId,
                    usuario.getId()
                );
            }
        );
    }

    @Test
    @DisplayName("Debe recuperar un usuario por UUID con bloqueo")
    void debeRecuperarUsuarioPorIdConBloqueo() {

        transactionTemplate.executeWithoutResult(
            status -> {

                Usuario usuario = usuarioRepository
                    .findByIdForUpdate(usuarioId)
                    .orElseThrow();

                assertEquals(
                    CORREO,
                    usuario.getCorreo()
                );
            }
        );
    }

    @Test
    @DisplayName("Debe recuperar por correo ignorando mayusculas")
    void debeIgnorarMayusculasDelCorreo() {

        transactionTemplate.executeWithoutResult(
            status -> {

                Usuario usuario = usuarioRepository
                    .findByCorreoForUpdate(
                        "CONCURRENCIA@EXAMPLE.COM"
                    )
                    .orElseThrow();

                assertEquals(
                    usuarioId,
                    usuario.getId()
                );
            }
        );
    }

    @Test
    @DisplayName("Debe devolver Optional vacio para un correo inexistente")
    void debeRechazarCorreoInexistente() {

        transactionTemplate.executeWithoutResult(
            status -> {

                assertTrue(
                    usuarioRepository
                        .findByCorreoForUpdate(
                            "inexistente@example.com"
                        )
                        .isEmpty()
                );
            }
        );
    }

    @Test
    @DisplayName("Debe devolver Optional vacio para un UUID inexistente")
    void debeRechazarIdInexistente() {

        transactionTemplate.executeWithoutResult(
            status -> {

                assertTrue(
                    usuarioRepository
                        .findByIdForUpdate(
                            UUID.randomUUID()
                        )
                        .isEmpty()
                );
            }
        );
    }

    @Test
    @DisplayName("Una segunda transaccion debe esperar la liberacion del bloqueo")
    void debeEsperarLiberacionDelBloqueo()
            throws Exception {

        CountDownLatch bloqueoAdquirido =
            new CountDownLatch(1);

        CountDownLatch liberarBloqueo =
            new CountDownLatch(1);

        CountDownLatch segundaSolicitudIniciada =
            new CountDownLatch(1);

        Future<?> primeraSolicitud =
            executorService.submit(
                () -> transactionTemplate
                    .executeWithoutResult(status -> {

                        Usuario usuario =
                            usuarioRepository
                                .findByCorreoForUpdate(
                                    CORREO
                                )
                                .orElseThrow();

                        usuario.registrarIntentoFallido();

                        bloqueoAdquirido.countDown();

                        esperarEvento(liberarBloqueo);
                    })
            );

        try {

            esperarEvento(bloqueoAdquirido);

            Future<?> segundaSolicitud =
                executorService.submit(
                    () -> transactionTemplate
                        .executeWithoutResult(status -> {

                            segundaSolicitudIniciada
                                .countDown();

                            Usuario usuario =
                                usuarioRepository
                                    .findByIdForUpdate(
                                        usuarioId
                                    )
                                    .orElseThrow();

                            usuario
                                .registrarIntentoFallido();
                        })
                );

            esperarEvento(
                segundaSolicitudIniciada
            );

            assertThrows(
                TimeoutException.class,
                () -> segundaSolicitud.get(
                    500,
                    TimeUnit.MILLISECONDS
                )
            );

            liberarBloqueo.countDown();

            primeraSolicitud.get(
                TIMEOUT_SEGUNDOS,
                TimeUnit.SECONDS
            );

            segundaSolicitud.get(
                TIMEOUT_SEGUNDOS,
                TimeUnit.SECONDS
            );

            assertEquals(
                2,
                consultarIntentosFallidos()
            );

        } finally {

            liberarBloqueo.countDown();
        }
    }

    @Test
    @DisplayName("No debe perder incrementos ante solicitudes concurrentes")
    void noDebePerderIncrementosConcurrentes()
            throws Exception {

        int cantidadSolicitudes = 8;

        CountDownLatch solicitudesPreparadas =
            new CountDownLatch(cantidadSolicitudes);

        CountDownLatch iniciarSolicitudes =
            new CountDownLatch(1);

        List<Future<?>> solicitudes =
            new ArrayList<>();

        for (int i = 0; i < cantidadSolicitudes; i++) {

            Future<?> solicitud =
                executorService.submit(() -> {

                    solicitudesPreparadas.countDown();

                    esperarEvento(iniciarSolicitudes);

                    transactionTemplate
                        .executeWithoutResult(status -> {

                            Usuario usuario =
                                usuarioRepository
                                    .findByIdForUpdate(
                                        usuarioId
                                    )
                                    .orElseThrow();

                            usuario
                                .registrarIntentoFallido();
                        });
                });

            solicitudes.add(solicitud);
        }

        try {

            esperarEvento(solicitudesPreparadas);

        } finally {

            iniciarSolicitudes.countDown();
        }

        for (Future<?> solicitud : solicitudes) {

            solicitud.get(
                TIMEOUT_SEGUNDOS,
                TimeUnit.SECONDS
            );
        }

        assertEquals(
            cantidadSolicitudes,
            consultarIntentosFallidos()
        );
    }

    @Test
    @DisplayName("Debe liberar el bloqueo despues de un rollback")
    void debeLiberarBloqueoDespuesDeRollback() {

        transactionTemplate.executeWithoutResult(
            status -> {

                Usuario usuario = usuarioRepository
                    .findByIdForUpdate(usuarioId)
                    .orElseThrow();

                usuario.registrarIntentoFallido();

                usuarioRepository.flush();

                status.setRollbackOnly();
            }
        );

        assertEquals(
            0,
            consultarIntentosFallidos()
        );

        transactionTemplate.executeWithoutResult(
            status -> {

                Usuario usuario = usuarioRepository
                    .findByIdForUpdate(usuarioId)
                    .orElseThrow();

                usuario.registrarIntentoFallido();
            }
        );

        assertEquals(
            1,
            consultarIntentosFallidos()
        );
    }

    // Metodos auxiliares

    private int consultarIntentosFallidos() {

        Integer intentos = transactionTemplate.execute(
            status -> {

                Usuario usuario = usuarioRepository
                    .findById(usuarioId)
                    .orElseThrow();

                return (int) usuario
                    .getIntentosFallidos();
            }
        );

        assertNotNull(intentos);

        return intentos;
    }

    private static void esperarEvento(
        CountDownLatch evento
    ) {

        try {

            boolean completado = evento.await(
                TIMEOUT_SEGUNDOS,
                TimeUnit.SECONDS
            );

            if (!completado) {

                throw new IllegalStateException(
                    "Tiempo de espera agotado"
                );
            }

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                "Ejecucion de prueba interrumpida",
                exception
            );
        }
    }
}
