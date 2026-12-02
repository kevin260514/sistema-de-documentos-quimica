package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidCredentialsException;
import ec.edu.uce.fq.pasantias.auth.exception.InvalidRefreshTokenException;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtService;
import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.auth.model.RefreshTokenResult;
import ec.edu.uce.fq.pasantias.auth.model.SessionResult;
import ec.edu.uce.fq.pasantias.auth.persistence.RefreshToken;
import ec.edu.uce.fq.pasantias.auth.persistence.RefreshTokenRepository;
import ec.edu.uce.fq.pasantias.auth.persistence.RefreshTokenRevocationReason;
import ec.edu.uce.fq.pasantias.auth.refresh.RefreshTokenHasher;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SessionAtomicityIntegrationTest
        extends JpaIntegrationTestSupport {

    private static final String PASSWORD =
        "Atomicity-test-password-2026";

    private static final String IP = "127.0.0.1";

    @Autowired
    private SessionService sessionService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RefreshTokenRepository tokenRepository;

    @Autowired
    private RefreshTokenHasher tokenHasher;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private Clock clock;

    @Autowired
    private JwtDecoder jwtDecoder;

    @MockitoSpyBean
    private JwtService jwtService;


    @Autowired
    private AuthParameterService authParameterService;

    @Autowired
    private JdbcTemplate jdbc;

    private TransactionTemplate transaction;

    private UUID usuarioId;

    private String correo;

    // =====================================================
    // TEST SETUP
    // =====================================================

    @BeforeEach
    void prepararPrueba() {

        transaction =
            new TransactionTemplate(transactionManager);

        correo = "atomicity-" + UUID.randomUUID()
            + "@example.com";

        usuarioId = transaction.execute(status -> {

            Usuario usuario = new Usuario(
                "0000000097",
                "Usuario",
                "Atomicity",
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

    // =====================================================
    // TEST CLEANUP
    // =====================================================

    @AfterEach
    void limpiarPrueba() {

        reset(jwtService);

        if (usuarioId == null) {
            return;
        }

        transaction.executeWithoutResult(status -> {

            List<RefreshToken> tokens =
                new ArrayList<>(
                    tokenRepository.findByUsuario_Id(
                        usuarioId
                    )
                );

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
                        "Invalid refresh token chain"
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

    // =====================================================
    // LOGIN ATOMICITY
    // =====================================================

    @Test
    void falloJwtDuranteLoginDebeRevertirSesion() {

        simularFalloJwt();

        assertThrows(
            IllegalStateException.class,
            this::iniciarSesion
        );

        transaction.executeWithoutResult(status -> {

            assertTrue(
                tokenRepository.findByUsuario_Id(
                    usuarioId
                ).isEmpty(),
                "No session should remain after rollback"
            );
        });

        verify(jwtService).generarAccessToken(
            any(AuthResult.class),
            any(RefreshTokenResult.class)
        );

        reset(jwtService);

        SessionResult sesion = iniciarSesion();

        assertNotNull(sesion.accessToken());
        assertNotNull(sesion.refreshToken());
    }

    // =====================================================
    // REFRESH ATOMICITY
    // =====================================================

    @Test
    void falloJwtDuranteRenovacionDebeConservarTokenOriginal() {

        SessionResult inicial = iniciarSesion();

        String tokenOriginal =
            inicial.refreshToken().tokenValue();

        simularFalloJwt();

        assertThrows(
            IllegalStateException.class,
            () -> sessionService.renovarSesion(
                tokenOriginal,
                IP
            )
        );

        transaction.executeWithoutResult(status -> {

            List<RefreshToken> familia =
                tokenRepository
                    .findByFamiliaIdOrderByEmitidoEnAsc(
                        inicial.familiaId()
                    );

            assertEquals(1, familia.size());

            RefreshToken original = familia.getFirst();

            assertFalse(original.estaRevocado());

            assertEquals(
                tokenHasher.calcularHash(tokenOriginal),
                original.getTokenHash()
            );
        });

        reset(jwtService);

        SessionResult renovada =
            sessionService.renovarSesion(
                tokenOriginal,
                IP
            );

        assertEquals(
            inicial.familiaId(),
            renovada.familiaId()
        );

        assertNotEquals(
            tokenOriginal,
            renovada.refreshToken().tokenValue()
        );
    }

    // =====================================================
    // FAILED CREDENTIALS
    // =====================================================

    @Test
    void credencialesIncorrectasDebenConservarIntentoFallido() {

        assertThrows(
            InvalidCredentialsException.class,
            () -> sessionService.iniciarSesion(
                new AuthCredentials(
                    correo,
                    "Incorrect-test-password-2026"
                ),
                IP
            )
        );

        transaction.executeWithoutResult(status -> {

            Usuario usuario = usuarioRepository
                .findById(usuarioId)
                .orElseThrow();

            assertEquals(
                1,
                usuario.getIntentosFallidos()
            );

            assertTrue(
                tokenRepository.findByUsuario_Id(
                    usuarioId
                ).isEmpty()
            );
        });
    }

    // =====================================================
    // TOKEN REUSE
    // =====================================================

    @Test
    void rechazoPorReutilizacionDebeConfirmarRevocacion() {

        SessionResult inicial = iniciarSesion();

        String tokenAnterior =
            inicial.refreshToken().tokenValue();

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

        transaction.executeWithoutResult(status -> {

            List<RefreshToken> familia =
                tokenRepository
                    .findByFamiliaIdOrderByEmitidoEnAsc(
                        inicial.familiaId()
                    );

            assertEquals(2, familia.size());

            assertTrue(
                familia.stream()
                    .allMatch(RefreshToken::estaRevocado)
            );

            RefreshToken sucesor =
                tokenRepository.findByTokenHash(
                    tokenHasher.calcularHash(
                        renovada.refreshToken().tokenValue()
                    )
                ).orElseThrow();

            assertEquals(
                RefreshTokenRevocationReason.REUTILIZACION,
                sucesor.getMotivoRevocacion()
            );
        });
    }

    // =====================================================
    // ACCOUNT LOCKOUT AND PERMANENT SESSION REVOCATION
    // =====================================================

    @Test
    void bloqueoDebeRevocarPermanentementeTodasLasSesiones() {

        SessionResult primera = iniciarSesion();

        SessionResult segunda = iniciarSesion();

        // Both sessions must be valid before account lockout.

        for (SessionResult sesion : List.of(primera, segunda)) {

            assertDoesNotThrow(() ->
                jwtDecoder.decode(
                    sesion.accessToken().tokenValue()
                )
            );
        }

        // Lock the account in a committed transaction.

        transaction.executeWithoutResult(status -> {

            Usuario usuario = usuarioRepository
                .findByIdForUpdate(usuarioId)
                .orElseThrow();

            usuario.bloquearHasta(
                clock.instant()
                    .plus(15, ChronoUnit.MINUTES)
            );

            usuarioRepository.flush();
        });

        // Verify automatic revocation by the V6 trigger.

        transaction.executeWithoutResult(status -> {

            List<RefreshToken> tokens =
                tokenRepository.findByUsuario_Id(
                    usuarioId
                );

            assertEquals(2, tokens.size());

            assertTrue(
                tokens.stream()
                    .allMatch(RefreshToken::estaRevocado)
            );

            assertTrue(
                tokens.stream().allMatch(token ->
                    token.getMotivoRevocacion()
                        == RefreshTokenRevocationReason
                            .ESTADO_USUARIO_INVALIDO
                )
            );
        });

        // Access tokens must be rejected during lockout.

        for (SessionResult sesion : List.of(primera, segunda)) {

            assertThrows(
                JwtException.class,
                () -> jwtDecoder.decode(
                    sesion.accessToken().tokenValue()
                )
            );
        }

        // Simulate account unlocking.

        transaction.executeWithoutResult(status -> {

            Usuario usuario = usuarioRepository
                .findByIdForUpdate(usuarioId)
                .orElseThrow();

            usuario.desbloquear();

            usuarioRepository.flush();
        });

        // Previously revoked sessions must remain invalid.

        for (SessionResult sesion : List.of(primera, segunda)) {

            assertThrows(
                JwtException.class,
                () -> jwtDecoder.decode(
                    sesion.accessToken().tokenValue()
                )
            );

            assertThrows(
                InvalidRefreshTokenException.class,
                () -> sessionService.renovarSesion(
                    sesion.refreshToken().tokenValue(),
                    IP
                )
            );
        }

        // A new login must create an independent session.

        SessionResult nueva = iniciarSesion();

        assertDoesNotThrow(() ->
            jwtDecoder.decode(
                nueva.accessToken().tokenValue()
            )
        );

        assertNotEquals(
            primera.familiaId(),
            nueva.familiaId()
        );

        assertNotEquals(
            segunda.familiaId(),
            nueva.familiaId()
        );

        // Only the newly created session may remain active.

        transaction.executeWithoutResult(status -> {

            List<RefreshToken> tokens =
                tokenRepository.findByUsuario_Id(
                    usuarioId
                );

            assertEquals(3, tokens.size());

            assertEquals(
                1L,
                tokens.stream()
                    .filter(token -> !token.estaRevocado())
                    .count()
            );
        });
    }

    // =====================================================
    // TEST HELPERS
    // =====================================================


    @Test
    void intentosFallidosDebenRevocarSesionesAlBloquearCuenta() {

        SessionResult inicial = iniciarSesion();

        int limite = authParameterService
            .obtenerParametros()
            .intentosBloqueo();

        for (int intento = 0; intento < limite; intento++) {

            assertThrows(
                InvalidCredentialsException.class,
                () -> sessionService.iniciarSesion(
                    new AuthCredentials(
                        correo,
                        "Incorrect-test-password-2026"
                    ),
                    IP
                )
            );
        }

        transaction.executeWithoutResult(status -> {

            Usuario usuario = usuarioRepository
                .findById(usuarioId)
                .orElseThrow();

            assertTrue(
                usuario.estaBloqueado(clock.instant())
            );

            List<RefreshToken> tokens =
                tokenRepository.findByUsuario_Id(usuarioId);

            assertEquals(1, tokens.size());

            assertTrue(tokens.getFirst().estaRevocado());

            assertEquals(
                RefreshTokenRevocationReason.ESTADO_USUARIO_INVALIDO,
                tokens.getFirst().getMotivoRevocacion()
            );
        });

        assertThrows(
            JwtException.class,
            () -> jwtDecoder.decode(
                inicial.accessToken().tokenValue()
            )
        );

        transaction.executeWithoutResult(status -> {

            Usuario usuario = usuarioRepository
                .findByIdForUpdate(usuarioId)
                .orElseThrow();

            usuario.desbloquear();

            usuarioRepository.flush();
        });

        assertThrows(
            JwtException.class,
            () -> jwtDecoder.decode(
                inicial.accessToken().tokenValue()
            )
        );

        assertThrows(
            InvalidRefreshTokenException.class,
            () -> sessionService.renovarSesion(
                inicial.refreshToken().tokenValue(),
                IP
            )
        );

        SessionResult nueva = iniciarSesion();

        assertNotEquals(
            inicial.familiaId(),
            nueva.familiaId()
        );
    }


    @Test
    void restaurarElRolNoReactivaNingunaSesionAnterior() {
        SessionResult primera = iniciarSesion();
        SessionResult segunda = iniciarSesion();

        jdbc.update("DELETE FROM usuario_rol WHERE usuario_id = ? AND rol = ?",
            usuarioId, Rol.ESTUDIANTE.name());
        jdbc.update("INSERT INTO usuario_rol (usuario_id, rol) VALUES (?, ?)",
            usuarioId, Rol.ESTUDIANTE.name());

        List<RefreshToken> tokens = tokenRepository.findByUsuario_Id(usuarioId);
        assertEquals(2, tokens.size());
        assertTrue(tokens.stream().allMatch(token ->
            token.estaRevocado()
                && token.getMotivoRevocacion() == RefreshTokenRevocationReason.CAMBIO_ROLES));

        for (SessionResult sesion : List.of(primera, segunda)) {
            assertThrows(JwtException.class,
                () -> jwtDecoder.decode(sesion.accessToken().tokenValue()));
            assertThrows(InvalidRefreshTokenException.class,
                () -> sessionService.renovarSesion(sesion.refreshToken().tokenValue(), IP));
        }

        assertDoesNotThrow(() -> jwtDecoder.decode(iniciarSesion().accessToken().tokenValue()));
    }

    @Test
    void unaOperacionSinCambiosORevertidaConservaLaSesion() {
        SessionResult sesion = iniciarSesion();

        jdbc.update("UPDATE usuario_rol SET rol = rol WHERE usuario_id = ?", usuarioId);
        jdbc.update("""
            INSERT INTO usuario_rol (usuario_id, rol)
            VALUES (?, ?) ON CONFLICT DO NOTHING
            """, usuarioId, Rol.ESTUDIANTE.name());
        transaction.executeWithoutResult(status -> {
            jdbc.update("UPDATE usuario_rol SET rol = ? WHERE usuario_id = ?",
                Rol.SECRETARIO.name(), usuarioId);
            status.setRollbackOnly();
        });

        assertDoesNotThrow(() -> jwtDecoder.decode(sesion.accessToken().tokenValue()));
        assertDoesNotThrow(() ->
            sessionService.renovarSesion(sesion.refreshToken().tokenValue(), IP));
    }

    @Test
    void laRenovacionEsperaElCambioDeRolesYRechazaLaSesionRevocada() throws Exception {
        SessionResult sesion = iniciarSesion();

        try (var executor = Executors.newSingleThreadExecutor()) {
            var refresh = transaction.execute(status -> {
                int connectionPid = jdbc.queryForObject("SELECT pg_backend_pid()", Integer.class);
                jdbc.update("UPDATE usuario_rol SET rol = ? WHERE usuario_id = ?",
                    Rol.SECRETARIO.name(), usuarioId);

                var request = executor.submit(() -> assertThrows(InvalidRefreshTokenException.class,
                    () -> sessionService.renovarSesion(sesion.refreshToken().tokenValue(), IP)));

                // Confirm the refresh has reached PostgreSQL while this transaction still holds the lock.
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
                while (System.nanoTime() < deadline) {
                    if (Boolean.TRUE.equals(jdbc.queryForObject("""
                        SELECT EXISTS (
                            SELECT 1 FROM pg_stat_activity
                            WHERE ? = ANY(pg_blocking_pids(pid))
                        )
                        """, Boolean.class, connectionPid))) {
                        return request;
                    }
                    LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10));
                }
                return fail("La renovación no esperó el bloqueo de la cuenta");
            });
            assertNotNull(refresh);
            refresh.get(10, TimeUnit.SECONDS);
        }

        assertThrows(JwtException.class, () -> jwtDecoder.decode(sesion.accessToken().tokenValue()));
    }

    private SessionResult iniciarSesion() {

        return sessionService.iniciarSesion(
            new AuthCredentials(
                correo,
                PASSWORD
            ),
            IP
        );
    }

    private void simularFalloJwt() {

        doThrow(
            new IllegalStateException(
                "Simulated JWT issuance failure"
            )
        ).when(jwtService).generarAccessToken(
            any(AuthResult.class),
            any(RefreshTokenResult.class)
        );
    }
}
