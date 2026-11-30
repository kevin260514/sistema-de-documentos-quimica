
package ec.edu.uce.fq.pasantias.auth.model;

import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SessionResultTest {

    private static final UUID USUARIO_ID =
        UUID.randomUUID();

    private static final UUID FAMILIA_ID =
        UUID.randomUUID();

    private static final Instant AHORA =
        Instant.parse("2026-11-29T15:00:00Z");

    private static final String ACCESS_TOKEN =
        "test-access-token";

    private static final String REFRESH_TOKEN =
        "A".repeat(43);

    private AuthResult authentication;

    private AccessToken accessToken;

    private RefreshTokenResult refreshToken;

    @BeforeEach
    void prepararPrueba() {

        authentication = new AuthResult(
            USUARIO_ID,
            "session-test@example.com",
            Set.of(Rol.ESTUDIANTE),
            AuthOrigen.LOCAL,
            true
        );

        accessToken = new AccessToken(
            ACCESS_TOKEN,
            AHORA,
            AHORA.plus(Duration.ofMinutes(15))
        );

        refreshToken = new RefreshTokenResult(
            USUARIO_ID,
            FAMILIA_ID,
            REFRESH_TOKEN,
            AHORA,
            AHORA.plus(Duration.ofHours(8))
        );
    }

    @Test
    @DisplayName("Debe construir una sesion valida")
    void debeConstruirSesionValida() {

        SessionResult sesion = crearSesion();

        assertAll(
            () -> assertSame(
                authentication,
                sesion.authentication()
            ),
            () -> assertSame(
                accessToken,
                sesion.accessToken()
            ),
            () -> assertSame(
                refreshToken,
                sesion.refreshToken()
            )
        );
    }

    @Test
    @DisplayName("Debe conservar el identificador del usuario")
    void debeConservarUsuario() {

        assertEquals(
            USUARIO_ID,
            crearSesion().usuarioId()
        );
    }

    @Test
    @DisplayName("Debe conservar el identificador de familia")
    void debeConservarFamilia() {

        assertEquals(
            FAMILIA_ID,
            crearSesion().familiaId()
        );
    }

    @Test
    @DisplayName("Debe conservar el cambio obligatorio de contrasena")
    void debeConservarCambioPassword() {

        assertTrue(
            crearSesion().debeCambiarPassword()
        );
    }

    @Test
    @DisplayName("Debe conservar una cuenta sin cambio obligatorio")
    void debeConservarCuentaSinCambioPassword() {

        AuthResult auth = new AuthResult(
            USUARIO_ID,
            "session-test@example.com",
            Set.of(Rol.ADMIN),
            AuthOrigen.LOCAL,
            false
        );

        SessionResult sesion = new SessionResult(
            auth,
            accessToken,
            refreshToken
        );

        assertFalse(
            sesion.debeCambiarPassword()
        );
    }

    @Test
    @DisplayName("Debe rechazar una autenticacion nula")
    void debeRechazarAutenticacionNula() {

        assertThrows(
            NullPointerException.class,
            () -> new SessionResult(
                null,
                accessToken,
                refreshToken
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar un access token nulo")
    void debeRechazarAccessTokenNulo() {

        assertThrows(
            NullPointerException.class,
            () -> new SessionResult(
                authentication,
                null,
                refreshToken
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar un refresh token nulo")
    void debeRechazarRefreshTokenNulo() {

        assertThrows(
            NullPointerException.class,
            () -> new SessionResult(
                authentication,
                accessToken,
                null
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar tokens pertenecientes a otro usuario")
    void debeRechazarUsuarioInconsistente() {

        RefreshTokenResult tokenAjeno =
            new RefreshTokenResult(
                UUID.randomUUID(),
                FAMILIA_ID,
                REFRESH_TOKEN,
                AHORA,
                AHORA.plus(Duration.ofHours(8))
            );

        assertThrows(
            IllegalArgumentException.class,
            () -> new SessionResult(
                authentication,
                accessToken,
                tokenAjeno
            )
        );
    }

    @Test
    @DisplayName("No debe exponer credenciales mediante toString")
    void noDebeExponerCredenciales() {

        String representacion =
            crearSesion().toString();

        assertAll(
            () -> assertFalse(
                representacion.contains(ACCESS_TOKEN)
            ),
            () -> assertFalse(
                representacion.contains(REFRESH_TOKEN)
            ),
            () -> assertFalse(
                representacion.contains(
                    authentication.correo()
                )
            )
        );
    }

    private SessionResult crearSesion() {

        return new SessionResult(
            authentication,
            accessToken,
            refreshToken
        );
    }
}
