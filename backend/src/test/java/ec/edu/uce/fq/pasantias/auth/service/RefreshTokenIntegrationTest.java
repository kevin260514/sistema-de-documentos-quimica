
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidCredentialsException;
import ec.edu.uce.fq.pasantias.auth.exception.InvalidRefreshTokenException;
import ec.edu.uce.fq.pasantias.auth.model.*;
import ec.edu.uce.fq.pasantias.auth.persistence.*;
import ec.edu.uce.fq.pasantias.auth.refresh.RefreshTokenHasher;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.usuario.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@Transactional(propagation = Propagation.NOT_SUPPORTED)
class RefreshTokenIntegrationTest
        extends JpaIntegrationTestSupport {

    private static final String PASSWORD =
        "Password-refresh-test-2026";

    private static final String IP = "127.0.0.1";

    @Autowired
    private SessionService sessionService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RefreshTokenRepository tokenRepository;

    @Autowired
    private RefreshTokenHasher hasher;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private Clock clock;

    private TransactionTemplate transaction;

    private UUID usuarioId;

    private String correo;

    @BeforeEach
    void prepararPrueba() {

        transaction =
            new TransactionTemplate(transactionManager);

        correo = "refresh-" + UUID.randomUUID()
            + "@example.com";

        usuarioId = transaction.execute(status -> {

            Usuario usuario = new Usuario(
                "0000000098",
                "Usuario",
                "Refresh",
                correo,
                passwordEncoder.encode(PASSWORD),
                clock.instant()
            );

            usuario.asignarRol(Rol.ESTUDIANTE);

            return usuarioRepository
                .saveAndFlush(usuario)
                .getId();
        });
    }

    @AfterEach
    void limpiarPrueba() {

        if (usuarioId == null) {
            return;
        }

        transaction.executeWithoutResult(status -> {

            List<RefreshToken> tokens =
                tokenRepository.findByUsuario_Id(
                    usuarioId
                );

            // Eliminar sucesores antes de sus predecesores.
            while (!tokens.isEmpty()) {

                List<RefreshToken> hojas =
                    tokens.stream()
                        .filter(token -> tokens.stream()
                            .noneMatch(otro ->
                                token.getId().equals(
                                    otro.getRotadoDesdeId()
                                )
                            )
                        )
                        .toList();

                if (hojas.isEmpty()) {
                    throw new IllegalStateException(
                        "Cadena de tokens inconsistente"
                    );
                }

                tokenRepository.deleteAll(hojas);
                tokenRepository.flush();

                tokens.removeAll(hojas);
            }

            usuarioRepository.deleteById(usuarioId);
            usuarioRepository.flush();
        });
    }

    @Test
    void debeEmitirSesionYGuardarSoloHash() {

        SessionResult sesion = iniciarSesion();

        RefreshTokenResult resultado =
            sesion.refreshToken();

        RefreshToken persistido =
            buscarToken(resultado.tokenValue());

        assertAll(
            () -> assertEquals(
                usuarioId,
                sesion.usuarioId()
            ),
            () -> assertEquals(
                hasher.calcularHash(resultado.tokenValue()),
                persistido.getTokenHash()
            ),
            () -> assertNotEquals(
                resultado.tokenValue(),
                persistido.getTokenHash()
            ),
            () -> assertEquals(
                Duration.ofHours(8),
                Duration.between(
                    persistido.getEmitidoEn(),
                    persistido.getExpiraEn()
                )
            ),
            () -> assertEquals(
                Duration.ofMinutes(15),
                Duration.between(
                    sesion.accessToken().issuedAt(),
                    sesion.accessToken().expiresAt()
                )
            ),
            () -> assertFalse(
                persistido.estaRevocado()
            )
        );
    }

    @Test
    void credencialesInvalidasNoDebenCrearSesion() {

        assertThrows(
            InvalidCredentialsException.class,
            () -> sessionService.iniciarSesion(
                new AuthCredentials(
                    correo,
                    "Password-incorrecto-2026"
                ),
                IP
            )
        );

        transaction.executeWithoutResult(status -> {

            assertTrue(
                tokenRepository.findByUsuario_Id(
                    usuarioId
                ).isEmpty()
            );

            Usuario usuario = usuarioRepository
                .findById(usuarioId)
                .orElseThrow();

            assertEquals(
                1,
                usuario.getIntentosFallidos()
            );
        });
    }

    @Test
    void debeRotarSinExtenderExpiracion() {

        SessionResult inicial = iniciarSesion();

        SessionResult renovada =
            sessionService.renovarSesion(
                inicial.refreshToken().tokenValue(),
                IP
            );

        RefreshToken anterior = buscarToken(
            inicial.refreshToken().tokenValue()
        );

        RefreshToken sucesor = buscarToken(
            renovada.refreshToken().tokenValue()
        );

        assertAll(
            () -> assertTrue(anterior.fueRotado()),
            () -> assertFalse(sucesor.estaRevocado()),
            () -> assertEquals(
                anterior.getFamiliaId(),
                sucesor.getFamiliaId()
            ),
            () -> assertEquals(
                anterior.getId(),
                sucesor.getRotadoDesdeId()
            ),
            () -> assertEquals(
                anterior.getExpiraEn(),
                sucesor.getExpiraEn()
            ),
            () -> assertNotEquals(
                anterior.getTokenHash(),
                sucesor.getTokenHash()
            )
        );
    }

    @Test
    void reutilizacionDebeRevocarSoloLaFamiliaAfectada() {

        SessionResult primera = iniciarSesion();
        SessionResult independiente = iniciarSesion();

        String tokenAnterior =
            primera.refreshToken().tokenValue();

        SessionResult renovada =
            sessionService.renovarSesion(
                tokenAnterior,
                IP
            );

        assertThrows(
            InvalidRefreshTokenException.class,
            () -> sessionService.renovarSesion(
                tokenAnterior,
                IP
            )
        );

        RefreshToken sucesor = buscarToken(
            renovada.refreshToken().tokenValue()
        );

        assertEquals(
            RefreshTokenRevocationReason.REUTILIZACION,
            sucesor.getMotivoRevocacion()
        );

        assertFalse(
            buscarToken(
                independiente.refreshToken().tokenValue()
            ).estaRevocado()
        );
    }

    @Test
    void debeCerrarSesionIndividualYGlobal() {

        SessionResult primera = iniciarSesion();
        SessionResult segunda = iniciarSesion();

        sessionService.cerrarSesion(
            usuarioId,
            primera.familiaId()
        );

        assertTrue(
            buscarToken(
                primera.refreshToken().tokenValue()
            ).estaRevocado()
        );

        assertFalse(
            buscarToken(
                segunda.refreshToken().tokenValue()
            ).estaRevocado()
        );

        sessionService.cerrarTodasLasSesiones(
            usuarioId
        );

        assertTrue(
            buscarToken(
                segunda.refreshToken().tokenValue()
            ).estaRevocado()
        );

        assertThrows(
            InvalidRefreshTokenException.class,
            () -> sessionService.renovarSesion(
                segunda.refreshToken().tokenValue(),
                IP
            )
        );
    }

    @Test
    void desactivacionDebeRevocarSesiones() {

        SessionResult sesion = iniciarSesion();

        transaction.executeWithoutResult(status -> {

            Usuario usuario = usuarioRepository
                .findByIdForUpdate(usuarioId)
                .orElseThrow();

            usuario.desactivar();

            usuarioRepository.flush();
        });

        assertEquals(
            RefreshTokenRevocationReason.USUARIO_DESACTIVADO,
            buscarToken(
                sesion.refreshToken().tokenValue()
            ).getMotivoRevocacion()
        );

        assertThrows(
            InvalidRefreshTokenException.class,
            () -> sessionService.renovarSesion(
                sesion.refreshToken().tokenValue(),
                IP
            )
        );
    }

    @Test
    void cambioPasswordDebeRevocarSesiones() {

        SessionResult sesion = iniciarSesion();

        transaction.executeWithoutResult(status -> {

            Usuario usuario = usuarioRepository
                .findByIdForUpdate(usuarioId)
                .orElseThrow();

            usuario.cambiarPasswordHash(
                passwordEncoder.encode(
                    "Nuevo-password-test-2026"
                )
            );

            usuarioRepository.flush();
        });

        assertEquals(
            RefreshTokenRevocationReason.CAMBIO_PASSWORD,
            buscarToken(
                sesion.refreshToken().tokenValue()
            ).getMotivoRevocacion()
        );

        assertThrows(
            InvalidRefreshTokenException.class,
            () -> sessionService.renovarSesion(
                sesion.refreshToken().tokenValue(),
                IP
            )
        );
    }

    @Test
    void errorDuranteRotacionDebeConservarTokenOriginal() {

        SessionResult sesion = iniciarSesion();

        String token =
            sesion.refreshToken().tokenValue();

        assertThrows(
            IllegalArgumentException.class,
            () -> sessionService.renovarSesion(
                token,
                "1".repeat(46)
            )
        );

        RefreshToken original =
            buscarToken(token);

        assertFalse(original.estaRevocado());

        transaction.executeWithoutResult(status -> {

            assertEquals(
                1,
                tokenRepository.findByUsuario_Id(
                    usuarioId
                ).size()
            );
        });
    }

    @Test
    void solicitudesConcurrentesNoDebenCrearDosSucesores()
            throws Exception {

        SessionResult sesion = iniciarSesion();

        String token =
            sesion.refreshToken().tokenValue();

        ExecutorService executor =
            Executors.newFixedThreadPool(2);

        CountDownLatch inicio =
            new CountDownLatch(1);

        Callable<Boolean> operacion = () -> {

            if (!inicio.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                    "Timeout de prueba"
                );
            }

            try {

                sessionService.renovarSesion(token, IP);

                return true;

            } catch (InvalidRefreshTokenException exception) {

                return false;
            }
        };

        try {

            Future<Boolean> primero =
                executor.submit(operacion);

            Future<Boolean> segundo =
                executor.submit(operacion);

            inicio.countDown();

            boolean resultadoPrimero =
                primero.get(30, TimeUnit.SECONDS);

            boolean resultadoSegundo =
                segundo.get(30, TimeUnit.SECONDS);

            assertNotEquals(
                resultadoPrimero,
                resultadoSegundo
            );

            transaction.executeWithoutResult(status -> {

                List<RefreshToken> familia =
                    tokenRepository
                        .findByFamiliaIdOrderByEmitidoEnAsc(
                            sesion.familiaId()
                        );

                assertEquals(2, familia.size());

                assertTrue(
                    familia.stream()
                        .allMatch(RefreshToken::estaRevocado)
                );

                assertEquals(
                    1L,
                    familia.stream()
                        .filter(RefreshToken::fueRotado)
                        .count()
                );
            });

        } finally {

            executor.shutdownNow();

            assertTrue(
                executor.awaitTermination(
                    30,
                    TimeUnit.SECONDS
                )
            );
        }
    }

    private SessionResult iniciarSesion() {

        return sessionService.iniciarSesion(
            new AuthCredentials(correo, PASSWORD),
            IP
        );
    }

    private RefreshToken buscarToken(String token) {

        return transaction.execute(status ->
            tokenRepository.findByTokenHash(
                hasher.calcularHash(token)
            ).orElseThrow()
        );
    }
}
