
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidCredentialsException;
import ec.edu.uce.fq.pasantias.auth.exception.InvalidRefreshTokenException;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtService;
import ec.edu.uce.fq.pasantias.auth.model.*;
import ec.edu.uce.fq.pasantias.auth.refresh.RefreshTokenOperations;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SessionServiceTest {

    private static final Instant AHORA =
        Instant.parse("2026-11-29T15:00:00Z");

    private static final String IP = "127.0.0.1";

    private static final String TOKEN =
        "A".repeat(43);

    private AuthenticationService authenticationService;

    private JwtService jwtService;

    private RefreshTokenOperations refreshTokenOperations;

    private SessionService sessionService;

    private AuthCredentials credentials;

    private AuthResult authentication;

    private AccessToken accessToken;

    private RefreshTokenResult refreshToken;

    @BeforeEach
    void prepararPrueba() {

        authenticationService =
            mock(AuthenticationService.class);

        jwtService =
            mock(JwtService.class);

        refreshTokenOperations =
            mock(RefreshTokenOperations.class);

        sessionService = new SessionService(
            authenticationService,
            jwtService,
            refreshTokenOperations
        );

        credentials = new AuthCredentials(
            "usuario@example.com",
            "Password-prueba-2026"
        );

        authentication = new AuthResult(
            UUID.randomUUID(),
            "usuario@example.com",
            Set.of(Rol.ESTUDIANTE),
            AuthOrigen.LOCAL,
            false
        );

        accessToken = new AccessToken(
            "test-access-token",
            AHORA,
            AHORA.plus(Duration.ofMinutes(15))
        );

        refreshToken = new RefreshTokenResult(
            authentication.usuarioId(),
            UUID.randomUUID(),
            TOKEN,
            AHORA,
            AHORA.plus(Duration.ofHours(8))
        );
    }

    // =====================================================
    // SESSION LOGIN
    // =====================================================

    @Test
    void debeIniciarSesionConAmbosTokens() {

        simularAutenticacionExitosa();

        when(jwtService.generarAccessToken(
            authentication,
            refreshToken
        )).thenReturn(accessToken);

        SessionResult resultado =
            sessionService.iniciarSesion(credentials, IP);

        assertAll(
            () -> assertEquals(
                authentication,
                resultado.authentication()
            ),
            () -> assertEquals(
                accessToken,
                resultado.accessToken()
            ),
            () -> assertEquals(
                refreshToken,
                resultado.refreshToken()
            )
        );

        var orden = inOrder(
            authenticationService,
            jwtService
        );

        orden.verify(authenticationService)
            .autenticarConSesion(credentials, IP);

        orden.verify(jwtService)
            .generarAccessToken(authentication, refreshToken);

        verifyNoInteractions(refreshTokenOperations);
    }

    @Test
    void noDebeEmitirJwtConCredencialesInvalidas() {

        when(authenticationService.autenticarConSesion(
            credentials,
            IP
        )).thenThrow(new InvalidCredentialsException());

        assertThrows(
            InvalidCredentialsException.class,
            () -> sessionService.iniciarSesion(
                credentials,
                IP
            )
        );

        verifyNoInteractions(
            jwtService,
            refreshTokenOperations
        );
    }

    // =====================================================
    // SESSION REFRESH
    // =====================================================

    @Test
    void debeRenovarSesionConTokensActualizados() {

        simularRotacionExitosa();

        when(jwtService.generarAccessToken(
            authentication,
            refreshToken
        )).thenReturn(accessToken);

        SessionResult resultado =
            sessionService.renovarSesion(TOKEN, IP);

        assertAll(
            () -> assertEquals(
                accessToken,
                resultado.accessToken()
            ),
            () -> assertEquals(
                refreshToken,
                resultado.refreshToken()
            ),
            () -> assertEquals(
                authentication.usuarioId(),
                resultado.usuarioId()
            )
        );

        var orden = inOrder(
            refreshTokenOperations,
            jwtService
        );

        orden.verify(refreshTokenOperations)
            .rotarToken(TOKEN, IP);

        orden.verify(jwtService)
            .generarAccessToken(authentication, refreshToken);

        verifyNoInteractions(authenticationService);
    }

    @ParameterizedTest
    @EnumSource(
        value = RefreshTokenRotationStatus.class,
        names = "EXITOSO",
        mode = EnumSource.Mode.EXCLUDE
    )
    void noDebeEmitirJwtSiFallaLaRotacion(
        RefreshTokenRotationStatus status
    ) {

        when(refreshTokenOperations.rotarToken(TOKEN, IP))
            .thenReturn(
                RefreshTokenRotationResult.fallido(status)
            );

        assertThrows(
            InvalidRefreshTokenException.class,
            () -> sessionService.renovarSesion(TOKEN, IP)
        );

        verifyNoInteractions(
            jwtService,
            authenticationService
        );

        verify(refreshTokenOperations)
            .rotarToken(TOKEN, IP);

        verifyNoMoreInteractions(refreshTokenOperations);
    }

    // =====================================================
    // ATOMIC SESSION ISSUANCE
    // =====================================================

    @Test
    void debePropagarErrorJwtDuranteLogin() {

        simularAutenticacionExitosa();

        IllegalStateException error =
            new IllegalStateException("Error JWT");

        when(jwtService.generarAccessToken(
            authentication,
            refreshToken
        )).thenThrow(error);

        assertSame(
            error,
            assertThrows(
                IllegalStateException.class,
                () -> sessionService.iniciarSesion(
                    credentials,
                    IP
                )
            )
        );

        verify(authenticationService)
            .autenticarConSesion(credentials, IP);

        verify(jwtService)
            .generarAccessToken(authentication, refreshToken);

        verifyNoInteractions(refreshTokenOperations);
    }

    @Test
    void debePropagarErrorJwtDuranteRenovacion() {

        simularRotacionExitosa();

        IllegalStateException error =
            new IllegalStateException("Error JWT");

        when(jwtService.generarAccessToken(
            authentication,
            refreshToken
        )).thenThrow(error);

        assertSame(
            error,
            assertThrows(
                IllegalStateException.class,
                () -> sessionService.renovarSesion(
                    TOKEN,
                    IP
                )
            )
        );

        verify(refreshTokenOperations)
            .rotarToken(TOKEN, IP);

        verify(jwtService)
            .generarAccessToken(authentication, refreshToken);

        verifyNoMoreInteractions(refreshTokenOperations);

        verifyNoInteractions(authenticationService);
    }

    @Test
    void noDebeRetornarSesionSiJwtEsNulo() {

        simularAutenticacionExitosa();

        when(jwtService.generarAccessToken(
            authentication,
            refreshToken
        )).thenReturn(null);

        assertThrows(
            RuntimeException.class,
            () -> sessionService.iniciarSesion(
                credentials,
                IP
            )
        );

        verify(jwtService)
            .generarAccessToken(authentication, refreshToken);

        verifyNoInteractions(refreshTokenOperations);
    }

    // =====================================================
    // SINGLE SESSION LOGOUT
    // =====================================================

    @Test
    void debeCerrarSesionIndividual() {

        SessionRevocationResult esperado =
            new SessionRevocationResult(
                refreshToken.usuarioId(),
                refreshToken.familiaId(),
                1,
                AHORA
            );

        when(refreshTokenOperations.revocarSesion(
            refreshToken.usuarioId(),
            refreshToken.familiaId()
        )).thenReturn(esperado);

        assertSame(
            esperado,
            sessionService.cerrarSesion(
                refreshToken.usuarioId(),
                refreshToken.familiaId()
            )
        );

        verify(refreshTokenOperations).revocarSesion(
            refreshToken.usuarioId(),
            refreshToken.familiaId()
        );

        verifyNoInteractions(
            authenticationService,
            jwtService
        );
    }

    // =====================================================
    // GLOBAL SESSION LOGOUT
    // =====================================================

    @Test
    void debeCerrarTodasLasSesiones() {

        SessionRevocationResult esperado =
            new SessionRevocationResult(
                authentication.usuarioId(),
                null,
                3,
                AHORA
            );

        when(refreshTokenOperations.revocarTodasLasSesiones(
            authentication.usuarioId()
        )).thenReturn(esperado);

        assertSame(
            esperado,
            sessionService.cerrarTodasLasSesiones(
                authentication.usuarioId()
            )
        );

        verify(refreshTokenOperations)
            .revocarTodasLasSesiones(
                authentication.usuarioId()
            );

        verifyNoInteractions(
            authenticationService,
            jwtService
        );
    }

    // =====================================================
    // TEST FIXTURES
    // =====================================================

    private void simularAutenticacionExitosa() {

        when(authenticationService.autenticarConSesion(
            credentials,
            IP
        )).thenReturn(
            SessionAuthenticationOutcome.exitoso(
                AuthenticationOutcome.success(authentication),
                refreshToken
            )
        );
    }

    private void simularRotacionExitosa() {

        when(refreshTokenOperations.rotarToken(TOKEN, IP))
            .thenReturn(
                RefreshTokenRotationResult.exitoso(
                    authentication,
                    refreshToken
                )
            );
    }
}
