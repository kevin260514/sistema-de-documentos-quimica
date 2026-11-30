
package ec.edu.uce.fq.pasantias.auth.model;

import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SessionAuthenticationOutcomeTest {

    private static final UUID USUARIO_ID =
        UUID.randomUUID();

    private static final UUID FAMILIA_ID =
        UUID.randomUUID();

    private static final Instant AHORA =
        Instant.parse("2026-11-29T15:00:00Z");

    private static final String TOKEN =
        "A".repeat(43);

    private AuthResult authentication;

    private AuthenticationOutcome authenticationOutcome;

    private RefreshTokenResult refreshToken;

    @BeforeEach
    void prepararPrueba() {

        authentication = new AuthResult(
            USUARIO_ID,
            "session-auth@example.com",
            Set.of(Rol.ESTUDIANTE),
            AuthOrigen.LOCAL,
            true
        );

        authenticationOutcome =
            AuthenticationOutcome.success(
                authentication
            );

        refreshToken = new RefreshTokenResult(
            USUARIO_ID,
            FAMILIA_ID,
            TOKEN,
            AHORA,
            AHORA.plus(Duration.ofHours(8))
        );
    }

    // =====================================================
    // SUCCESSFUL AUTHENTICATION
    // =====================================================

    @Test
    @DisplayName("Debe construir una autenticacion con sesion exitosa")
    void debeConstruirSesionExitosa() {

        SessionAuthenticationOutcome resultado =
            crearResultadoExitoso();

        assertAll(
            () -> assertTrue(
                resultado.esExitoso()
            ),
            () -> assertSame(
                authenticationOutcome,
                resultado.authenticationOutcome()
            ),
            () -> assertSame(
                refreshToken,
                resultado.refreshToken()
            )
        );
    }

    @Test
    @DisplayName("Debe conservar la autenticacion del usuario")
    void debeConservarAutenticacion() {

        assertSame(
            authentication,
            crearResultadoExitoso()
                .obtenerAutenticacion()
                .orElseThrow()
        );
    }

    @Test
    @DisplayName("Debe conservar el refresh token emitido")
    void debeConservarRefreshToken() {

        assertSame(
            refreshToken,
            crearResultadoExitoso()
                .obtenerRefreshToken()
                .orElseThrow()
        );
    }

    @Test
    @DisplayName("Debe conservar el identificador del usuario")
    void debeConservarUsuario() {

        SessionAuthenticationOutcome resultado =
            crearResultadoExitoso();

        assertEquals(
            resultado.obtenerAutenticacion()
                .orElseThrow()
                .usuarioId(),

            resultado.obtenerRefreshToken()
                .orElseThrow()
                .usuarioId()
        );
    }

    @Test
    @DisplayName("Debe conservar el cambio obligatorio de contrasena")
    void debeConservarCambioPassword() {

        assertTrue(
            crearResultadoExitoso()
                .obtenerAutenticacion()
                .orElseThrow()
                .debeCambiarPassword()
        );
    }

    // =====================================================
    // FAILED AUTHENTICATION
    // =====================================================

    @ParameterizedTest
    @EnumSource(
        value = AuthenticationStatus.class,
        names = {"SUCCESS"},
        mode = EnumSource.Mode.EXCLUDE
    )
    @DisplayName("Una autenticacion fallida no debe contener credenciales")
    void debeConstruirResultadoFallido(
        AuthenticationStatus status
    ) {

        AuthenticationOutcome fallo =
            AuthenticationOutcome.failure(
                status
            );

        SessionAuthenticationOutcome resultado =
            SessionAuthenticationOutcome.fallido(
                fallo
            );

        assertAll(
            () -> assertFalse(
                resultado.esExitoso()
            ),
            () -> assertTrue(
                resultado.obtenerAutenticacion()
                    .isEmpty()
            ),
            () -> assertTrue(
                resultado.obtenerRefreshToken()
                    .isEmpty()
            ),
            () -> assertNull(
                resultado.refreshToken()
            ),
            () -> assertEquals(
                status,
                resultado.authenticationOutcome()
                    .getStatus()
            )
        );
    }

    @Test
    @DisplayName("Debe conservar el rechazo por credenciales invalidas")
    void debeConservarCredencialesInvalidas() {

        AuthenticationOutcome fallo =
            AuthenticationOutcome.failure(
                AuthenticationStatus.INVALID_CREDENTIALS
            );

        SessionAuthenticationOutcome resultado =
            SessionAuthenticationOutcome.fallido(
                fallo
            );

        assertEquals(
            AuthenticationStatus.INVALID_CREDENTIALS,
            resultado.authenticationOutcome()
                .getStatus()
        );
    }

    @Test
    @DisplayName("Debe conservar el rechazo por cuenta bloqueada")
    void debeConservarCuentaBloqueada() {

        SessionAuthenticationOutcome resultado =
            SessionAuthenticationOutcome.fallido(
                AuthenticationOutcome.failure(
                    AuthenticationStatus.ACCOUNT_LOCKED
                )
            );

        assertFalse(
            resultado.esExitoso()
        );

        assertEquals(
            AuthenticationStatus.ACCOUNT_LOCKED,
            resultado.authenticationOutcome()
                .getStatus()
        );
    }

    // =====================================================
    // CONSISTENCY VALIDATION
    // =====================================================

    @Test
    @DisplayName("Debe rechazar una autenticacion nula")
    void debeRechazarAutenticacionNula() {

        assertThrows(
            NullPointerException.class,
            () -> new SessionAuthenticationOutcome(
                null,
                refreshToken
            )
        );
    }

    @Test
    @DisplayName("Debe impedir sesiones exitosas sin refresh token")
    void debeImpedirSesionSinToken() {

        assertThrows(
            NullPointerException.class,
            () -> SessionAuthenticationOutcome.exitoso(
                authenticationOutcome,
                null
            )
        );
    }

    @Test
    @DisplayName("Debe impedir sesiones con usuarios diferentes")
    void debeImpedirUsuariosDiferentes() {

        RefreshTokenResult tokenAjeno =
            new RefreshTokenResult(
                UUID.randomUUID(),
                FAMILIA_ID,
                TOKEN,
                AHORA,
                AHORA.plus(Duration.ofHours(8))
            );

        assertThrows(
            IllegalArgumentException.class,
            () -> SessionAuthenticationOutcome.exitoso(
                authenticationOutcome,
                tokenAjeno
            )
        );
    }

    @Test
    @DisplayName("Una autenticacion fallida no puede contener un token")
    void debeImpedirTokenEnAutenticacionFallida() {

        AuthenticationOutcome fallo =
            AuthenticationOutcome.failure(
                AuthenticationStatus.INVALID_CREDENTIALS
            );

        assertThrows(
            IllegalArgumentException.class,
            () -> new SessionAuthenticationOutcome(
                fallo,
                refreshToken
            )
        );
    }

    @Test
    @DisplayName("Debe impedir construir un exito desde un rechazo")
    void debeImpedirExitoDesdeRechazo() {

        AuthenticationOutcome fallo =
            AuthenticationOutcome.failure(
                AuthenticationStatus.ACCOUNT_DISABLED
            );

        assertThrows(
            IllegalArgumentException.class,
            () -> SessionAuthenticationOutcome.exitoso(
                fallo,
                refreshToken
            )
        );
    }

    @Test
    @DisplayName("Debe impedir construir un fallo desde un exito")
    void debeImpedirFalloDesdeExito() {

        assertThrows(
            IllegalArgumentException.class,
            () -> SessionAuthenticationOutcome.fallido(
                authenticationOutcome
            )
        );
    }

    // =====================================================
    // SENSITIVE INFORMATION
    // =====================================================

    @Test
    @DisplayName("No debe exponer el refresh token mediante toString")
    void noDebeExponerRefreshToken() {

        assertFalse(
            crearResultadoExitoso()
                .toString()
                .contains(TOKEN)
        );
    }

    @Test
    @DisplayName("No debe exponer el correo del usuario")
    void noDebeExponerCorreo() {

        assertFalse(
            crearResultadoExitoso()
                .toString()
                .contains(authentication.correo())
        );
    }

    // =====================================================
    // TEST HELPERS
    // =====================================================

    private SessionAuthenticationOutcome crearResultadoExitoso() {

        return SessionAuthenticationOutcome.exitoso(
            authenticationOutcome,
            refreshToken
        );
    }
}
