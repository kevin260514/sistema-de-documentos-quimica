
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.SessionResult;
import ec.edu.uce.fq.pasantias.auth.persistence.RefreshToken;
import ec.edu.uce.fq.pasantias.auth.persistence.RefreshTokenRepository;
import ec.edu.uce.fq.pasantias.auth.persistence.RefreshTokenRevocationReason;
import ec.edu.uce.fq.pasantias.auth.refresh.RefreshTokenGenerator;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@TestPropertySource(properties = {
    "app.refresh-token.cleanup-cron=-"
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class RefreshTokenCleanupIntegrationTest
        extends JpaIntegrationTestSupport {

    private static final String PASSWORD =
        "Cleanup-test-password-2026";

    private static final String IP = "127.0.0.1";

    @Autowired
    private RefreshTokenCleanupService cleanupService;

    @Autowired
    private RefreshTokenRepository tokenRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RefreshTokenGenerator generator;

    @Autowired
    private RefreshTokenHasher hasher;

    @Autowired
    private SessionService sessionService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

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

        correo = "cleanup-" + UUID.randomUUID()
            + "@example.com";

        usuarioId = transaction.execute(status -> {

            Usuario usuario = new Usuario(
                "0000000095",
                "Usuario",
                "Cleanup",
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

        if (usuarioId == null) {
            return;
        }

        transaction.executeWithoutResult(status -> {

            jdbcTemplate.update(
                "DELETE FROM refresh_token WHERE usuario_id = ?",
                usuarioId
            );

            usuarioRepository.deleteById(usuarioId);
            usuarioRepository.flush();
        });
    }

    // =====================================================
    // EXPIRED TOKEN CLEANUP
    // =====================================================

    @Test
    void debeEliminarTokenExpirado() {

        UUID familiaId = crearFamiliaExpirada(false);

        assertEquals(1, contarTokens(familiaId));

        cleanupService.limpiarTokensExpirados();

        assertEquals(0, contarTokens(familiaId));
    }

    @Test
    void debeEliminarCadenaCompletaExpirada() {

        UUID familiaId = crearFamiliaExpirada(true);

        assertEquals(2, contarTokens(familiaId));

        cleanupService.limpiarTokensExpirados();

        assertEquals(0, contarTokens(familiaId));
    }

    // =====================================================
    // ACTIVE SESSION PRESERVATION
    // =====================================================

    @Test
    void debeConservarSesionVigente() {

        SessionResult sesion = iniciarSesion();

        cleanupService.limpiarTokensExpirados();

        assertEquals(
            1,
            contarTokens(sesion.familiaId())
        );

        SessionResult renovada =
            sessionService.renovarSesion(
                sesion.refreshToken().tokenValue(),
                IP
            );

        assertEquals(
            sesion.familiaId(),
            renovada.familiaId()
        );
    }

    @Test
    void debeConservarCadenaVigente() {

        SessionResult inicial = iniciarSesion();

        sessionService.renovarSesion(
            inicial.refreshToken().tokenValue(),
            IP
        );

        cleanupService.limpiarTokensExpirados();

        assertEquals(
            2,
            contarTokens(inicial.familiaId())
        );
    }

    // =====================================================
    // SELECTIVE CLEANUP
    // =====================================================

    @Test
    void debeEliminarSoloFamiliasExpiradas() {

        UUID familiaExpirada =
            crearFamiliaExpirada(true);

        SessionResult sesionVigente =
            iniciarSesion();

        cleanupService.limpiarTokensExpirados();

        assertAll(
            () -> assertEquals(
                0,
                contarTokens(familiaExpirada)
            ),
            () -> assertEquals(
                1,
                contarTokens(sesionVigente.familiaId())
            )
        );
    }

    @Test
    void limpiezaDebeSerIdempotente() {

        UUID familiaId =
            crearFamiliaExpirada(true);

        cleanupService.limpiarTokensExpirados();

        assertEquals(0, contarTokens(familiaId));

        assertDoesNotThrow(
            cleanupService::limpiarTokensExpirados
        );

        assertEquals(0, contarTokens(familiaId));
    }

    // =====================================================
    // TEST HELPERS
    // =====================================================

    private SessionResult iniciarSesion() {

        return sessionService.iniciarSesion(
            new AuthCredentials(correo, PASSWORD),
            IP
        );
    }

    private long contarTokens(UUID familiaId) {

        return transaction.execute(status ->
            (long) tokenRepository
                .findByFamiliaIdOrderByEmitidoEnAsc(
                    familiaId
                )
                .size()
        );
    }

    private UUID crearFamiliaExpirada(
        boolean conSucesor
    ) {

        return transaction.execute(status -> {

            Usuario usuario = usuarioRepository
                .findById(usuarioId)
                .orElseThrow();

            Instant ahora = clock.instant()
                .truncatedTo(ChronoUnit.MICROS);

            Instant emitidoEn =
                ahora.minus(9, ChronoUnit.HOURS);

            Instant expiraEn =
                emitidoEn.plus(8, ChronoUnit.HOURS);

            RefreshToken inicial = new RefreshToken(
                usuario,
                generarHash(),
                emitidoEn,
                expiraEn,
                IP
            );

            inicial = tokenRepository
                .saveAndFlush(inicial);

            UUID familiaId = inicial.getFamiliaId();

            if (conSucesor) {

                Instant rotadoEn =
                    emitidoEn.plus(1, ChronoUnit.HOURS);

                inicial.revocar(
                    rotadoEn,
                    RefreshTokenRevocationReason.ROTACION
                );

                tokenRepository.flush();

                RefreshToken sucesor =
                    inicial.crearSucesor(
                        generarHash(),
                        rotadoEn,
                        IP
                    );

                tokenRepository.saveAndFlush(sucesor);
            }

            return familiaId;
        });
    }

    private String generarHash() {

        return hasher.calcularHash(
            generator.generarToken()
        );
    }
}
