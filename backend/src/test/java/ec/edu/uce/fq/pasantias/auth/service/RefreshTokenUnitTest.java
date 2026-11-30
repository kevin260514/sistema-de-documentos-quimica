
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.cookie.RefreshTokenCookieService;
import ec.edu.uce.fq.pasantias.auth.exception.InvalidRefreshTokenException;
import ec.edu.uce.fq.pasantias.auth.exception.SessionIssuanceException;
import ec.edu.uce.fq.pasantias.auth.model.*;
import ec.edu.uce.fq.pasantias.auth.persistence.*;
import ec.edu.uce.fq.pasantias.auth.refresh.*;
import ec.edu.uce.fq.pasantias.usuario.*;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import org.springframework.http.ResponseCookie;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RefreshTokenUnitTest {

    private static final Instant AHORA =
        Instant.parse("2026-11-29T15:00:00Z");

    private static final Duration DURACION =
        Duration.ofHours(8);

    private static final Clock CLOCK =
        Clock.fixed(AHORA, ZoneOffset.UTC);

    private static final String IP = "127.0.0.1";

    private static final String TOKEN =
        "A".repeat(43);

    private static final String NUEVO_TOKEN =
        "B" + "A".repeat(42);

    private final RefreshTokenHasher hasher =
        new RefreshTokenHasher();

    private Usuario usuario;

    @BeforeEach
    void prepararUsuario() {

        usuario = new Usuario(
            "0000000001",
            "Usuario",
            "Prueba",
            "refresh@example.com",
            "test-password-hash",
            AHORA.minusSeconds(3600)
        );

        usuario.asignarRol(Rol.ESTUDIANTE);
    }

    private RefreshTokenResult crearResultado(
        Instant emision,
        Instant expiracion
    ) {

        return new RefreshTokenResult(
            usuario.getId(),
            UUID.randomUUID(),
            TOKEN,
            emision,
            expiracion
        );
    }

    // =====================================================
    // COOKIE SECURITY
    // =====================================================

    @Nested
    class Cookies {

        private final RefreshTokenCookieService service =
            new RefreshTokenCookieService(
                CLOCK,
                hasher
            );

        @Test
        void debeCrearCookieSegura() {

            ResponseCookie cookie = service.crearCookie(
                crearResultado(
                    AHORA,
                    AHORA.plus(DURACION)
                )
            );

            assertAll(
                () -> assertEquals(
                    "__Secure-refresh_token",
                    cookie.getName()
                ),
                () -> assertEquals(
                    TOKEN,
                    cookie.getValue()
                ),
                () -> assertTrue(cookie.isHttpOnly()),
                () -> assertTrue(cookie.isSecure()),
                () -> assertEquals(
                    "Strict",
                    cookie.getSameSite()
                ),
                () -> assertEquals(
                    "/api/auth",
                    cookie.getPath()
                ),
                () -> assertNull(cookie.getDomain()),
                () -> assertEquals(
                    DURACION,
                    cookie.getMaxAge()
                )
            );
        }

        @Test
        void debeRespetarDuracionRestante() {

            ResponseCookie cookie = service.crearCookie(
                crearResultado(
                    AHORA.minus(Duration.ofHours(7)),
                    AHORA.plus(Duration.ofHours(1))
                )
            );

            assertEquals(
                Duration.ofHours(1),
                cookie.getMaxAge()
            );
        }

        @Test
        void debeRechazarTokenExpirado() {

            RefreshTokenResult resultado =
                crearResultado(
                    AHORA.minus(DURACION),
                    AHORA
                );

            assertThrows(
                InvalidRefreshTokenException.class,
                () -> service.crearCookie(resultado)
            );
        }

        @Test
        void debeEliminarCookieSeguramente() {

            ResponseCookie cookie =
                service.eliminarCookie();

            assertAll(
                () -> assertEquals(
                    "",
                    cookie.getValue()
                ),
                () -> assertEquals(
                    Duration.ZERO,
                    cookie.getMaxAge()
                ),
                () -> assertTrue(cookie.isSecure()),
                () -> assertTrue(cookie.isHttpOnly()),
                () -> assertEquals(
                    "/api/auth",
                    cookie.getPath()
                ),
                () -> assertEquals(
                    "Strict",
                    cookie.getSameSite()
                )
            );
        }

        @Test
        void debeExtraerCookieValida() {

            MockHttpServletRequest request =
                new MockHttpServletRequest();

            request.setCookies(
                new Cookie(
                    RefreshTokenCookieService.COOKIE_NAME,
                    TOKEN
                )
            );

            assertEquals(
                TOKEN,
                service.extraerToken(request)
            );
        }

        @Test
        void debeRechazarCookieAusente() {

            assertThrows(
                InvalidRefreshTokenException.class,
                () -> service.extraerToken(
                    new MockHttpServletRequest()
                )
            );
        }

        @Test
        void debeRechazarCookiesDuplicadas() {

            MockHttpServletRequest request =
                new MockHttpServletRequest();

            request.setCookies(
                new Cookie(
                    RefreshTokenCookieService.COOKIE_NAME,
                    TOKEN
                ),
                new Cookie(
                    RefreshTokenCookieService.COOKIE_NAME,
                    NUEVO_TOKEN
                )
            );

            assertThrows(
                InvalidRefreshTokenException.class,
                () -> service.extraerToken(request)
            );
        }

        @Test
        void debeRechazarCookieInvalida() {

            MockHttpServletRequest request =
                new MockHttpServletRequest();

            request.setCookies(
                new Cookie(
                    RefreshTokenCookieService.COOKIE_NAME,
                    "invalid-token"
                )
            );

            assertThrows(
                InvalidRefreshTokenException.class,
                () -> service.extraerToken(request)
            );
        }
    }

    // =====================================================
    // INITIAL SESSION ISSUANCE
    // =====================================================

    @Nested
    class EmisionInicial {

        private RefreshTokenRepository repository;

        private RefreshTokenGenerator generator;

        private RefreshTokenIssuer issuer;

        @BeforeEach
        void prepararServicio() {

            repository =
                mock(RefreshTokenRepository.class);

            generator =
                mock(RefreshTokenGenerator.class);

            issuer = new RefreshTokenIssuer(
                repository,
                generator,
                hasher,
                DURACION,
                CLOCK
            );
        }

        @Test
        void debeEmitirTokenYGuardarSoloHash() {

            when(generator.generarToken())
                .thenReturn(TOKEN);

            when(repository.saveAndFlush(
                any(RefreshToken.class)
            )).thenAnswer(
                invocation -> invocation.getArgument(0)
            );

            RefreshTokenResult resultado =
                issuer.emitirTokenInicial(usuario, IP);

            assertAll(
                () -> assertEquals(
                    TOKEN,
                    resultado.tokenValue()
                ),
                () -> assertEquals(
                    AHORA.plus(DURACION),
                    resultado.expiresAt()
                ),
                () -> assertEquals(
                    usuario.getId(),
                    resultado.usuarioId()
                )
            );

            verify(repository).saveAndFlush(
                argThat(token ->
                    token.getTokenHash().equals(
                        hasher.calcularHash(TOKEN)
                    )
                    && token.esTokenInicial()
                    && !token.estaRevocado()
                    && token.getFamiliaId().equals(
                        resultado.familiaId()
                    )
                )
            );
        }

        @Test
        void debeRechazarUsuarioInactivo() {

            usuario.desactivar();

            assertThrows(
                SessionIssuanceException.class,
                () -> issuer.emitirTokenInicial(
                    usuario,
                    IP
                )
            );

            verifyNoInteractions(
                repository,
                generator
            );
        }

        @Test
        void debeRechazarUsuarioBloqueado() {

            usuario.bloquearHasta(
                AHORA.plusSeconds(600)
            );

            assertThrows(
                SessionIssuanceException.class,
                () -> issuer.emitirTokenInicial(
                    usuario,
                    IP
                )
            );

            verifyNoInteractions(
                repository,
                generator
            );
        }

        @Test
        void debeRechazarUsuarioSinRoles() {

            usuario.retirarRol(Rol.ESTUDIANTE);

            assertThrows(
                SessionIssuanceException.class,
                () -> issuer.emitirTokenInicial(
                    usuario,
                    IP
                )
            );

            verifyNoInteractions(
                repository,
                generator
            );
        }
    }

    // =====================================================
    // ROTATION AND REVOCATION
    // =====================================================

    @Nested
    class RotacionYRevocacion {

        private RefreshTokenRepository repository;

        private UsuarioRepository usuarios;

        private RefreshTokenGenerator generator;

        private AuthenticationLockPolicy lockPolicy;

        private RefreshTokenTransactionService service;

        private RefreshToken token;

        private String hash;

        @BeforeEach
        void prepararServicio() {

            repository =
                mock(RefreshTokenRepository.class);

            usuarios =
                mock(UsuarioRepository.class);

            generator =
                mock(RefreshTokenGenerator.class);

            lockPolicy =
                mock(AuthenticationLockPolicy.class);

            service = new RefreshTokenTransactionService(
                repository,
                usuarios,
                generator,
                hasher,
                lockPolicy,
                CLOCK
            );

            hash = hasher.calcularHash(TOKEN);

            token = new RefreshToken(
                usuario,
                hash,
                AHORA.minusSeconds(3600),
                AHORA.plusSeconds(25200),
                IP
            );
        }

        @Test
        void debeRechazarTokenInvalido() {

            RefreshTokenRotationResult resultado =
                service.rotarToken("invalid", IP);

            assertEquals(
                RefreshTokenRotationStatus.TOKEN_INVALIDO,
                resultado.status()
            );

            verifyNoInteractions(
                repository,
                usuarios,
                generator,
                lockPolicy
            );
        }

        @Test
        void debeRechazarTokenDesconocido() {

            when(repository.findUsuarioIdByTokenHash(hash))
                .thenReturn(Optional.empty());

            RefreshTokenRotationResult resultado =
                service.rotarToken(TOKEN, IP);

            assertEquals(
                RefreshTokenRotationStatus.TOKEN_DESCONOCIDO,
                resultado.status()
            );

            verifyNoInteractions(usuarios, generator);
        }

        @Test
        void debeRotarTokenSinExtenderExpiracion() {

            simularTokenExistente();

            when(generator.generarToken())
                .thenReturn(NUEVO_TOKEN);

            when(repository.saveAndFlush(
                any(RefreshToken.class)
            )).thenAnswer(
                invocation -> invocation.getArgument(0)
            );

            RefreshTokenRotationResult resultado =
                service.rotarToken(TOKEN, IP);

            assertAll(
                () -> assertTrue(resultado.esExitoso()),
                () -> assertTrue(token.fueRotado()),
                () -> assertEquals(
                    NUEVO_TOKEN,
                    resultado.refreshToken().tokenValue()
                ),
                () -> assertEquals(
                    token.getFamiliaId(),
                    resultado.refreshToken().familiaId()
                ),
                () -> assertEquals(
                    token.getExpiraEn(),
                    resultado.refreshToken().expiresAt()
                )
            );

            var orden = inOrder(
                lockPolicy,
                usuarios,
                repository
            );

            orden.verify(lockPolicy).aplicar();

            orden.verify(repository)
                .findUsuarioIdByTokenHash(hash);

            orden.verify(usuarios)
                .findByIdForUpdate(usuario.getId());

            orden.verify(repository)
                .findByTokenHashForUpdate(hash);

            orden.verify(repository).flush();

            orden.verify(repository).saveAndFlush(
                argThat(sucesor ->
                    token.getId().equals(
                        sucesor.getRotadoDesdeId()
                    )
                    && hasher.calcularHash(NUEVO_TOKEN)
                        .equals(sucesor.getTokenHash())
                )
            );
        }

        @Test
        void debeRevocarFamiliaPorReutilizacion() {

            token.revocar(
                AHORA.minusSeconds(60),
                RefreshTokenRevocationReason.ROTACION
            );

            simularTokenExistente();

            RefreshTokenRotationResult resultado =
                service.rotarToken(TOKEN, IP);

            assertTrue(
                resultado.detectoReutilizacion()
            );

            verify(repository).revocarTokensPorFamilia(
                usuario.getId(),
                token.getFamiliaId(),
                AHORA,
                RefreshTokenRevocationReason.REUTILIZACION
            );

            verifyNoInteractions(generator);
        }

        @Test
        void debeRechazarTokenRevocado() {

            token.revocar(
                AHORA.minusSeconds(60),
                RefreshTokenRevocationReason.CIERRE_SESION
            );

            simularTokenExistente();

            RefreshTokenRotationResult resultado =
                service.rotarToken(TOKEN, IP);

            assertEquals(
                RefreshTokenRotationStatus.TOKEN_REVOCADO,
                resultado.status()
            );

            verifyNoInteractions(generator);
        }

        @Test
        void debeRechazarUsuarioInactivo() {

            usuario.desactivar();

            simularTokenExistente();

            RefreshTokenRotationResult resultado =
                service.rotarToken(TOKEN, IP);

            assertEquals(
                RefreshTokenRotationStatus.USUARIO_INACTIVO,
                resultado.status()
            );

            verify(repository)
                .revocarTokensPorUsuarioConMotivo(
                    usuario.getId(),
                    AHORA,
                    RefreshTokenRevocationReason.USUARIO_DESACTIVADO
                );

            verifyNoInteractions(generator);
        }

        @Test
        void debeRevocarUnaSesion() {

            when(usuarios.findByIdForUpdate(
                usuario.getId()
            )).thenReturn(Optional.of(usuario));

            when(repository.revocarTokensPorFamilia(
                usuario.getId(),
                token.getFamiliaId(),
                AHORA,
                RefreshTokenRevocationReason.CIERRE_SESION
            )).thenReturn(1);

            SessionRevocationResult resultado =
                service.revocarSesion(
                    usuario.getId(),
                    token.getFamiliaId()
                );

            assertAll(
                () -> assertTrue(resultado.modificoTokens()),
                () -> assertFalse(resultado.esRevocacionGlobal()),
                () -> assertEquals(
                    1,
                    resultado.tokensRevocados()
                )
            );
        }

        @Test
        void debeRevocarTodasLasSesiones() {

            when(usuarios.findByIdForUpdate(
                usuario.getId()
            )).thenReturn(Optional.of(usuario));

            when(repository.revocarTokensPorUsuarioConMotivo(
                usuario.getId(),
                AHORA,
                RefreshTokenRevocationReason.CIERRE_GLOBAL
            )).thenReturn(3);

            SessionRevocationResult resultado =
                service.revocarTodasLasSesiones(
                    usuario.getId()
                );

            assertAll(
                () -> assertTrue(resultado.esRevocacionGlobal()),
                () -> assertEquals(
                    3,
                    resultado.tokensRevocados()
                )
            );
        }

        private void simularTokenExistente() {

            when(repository.findUsuarioIdByTokenHash(hash))
                .thenReturn(Optional.of(usuario.getId()));

            when(usuarios.findByIdForUpdate(usuario.getId()))
                .thenReturn(Optional.of(usuario));

            when(repository.findByTokenHashForUpdate(hash))
                .thenReturn(Optional.of(token));
        }
    }
}
