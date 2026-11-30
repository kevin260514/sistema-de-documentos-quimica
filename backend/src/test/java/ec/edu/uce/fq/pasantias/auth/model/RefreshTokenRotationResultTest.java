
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

class RefreshTokenRotationResultTest {

    private static final UUID USUARIO_ID =
        UUID.randomUUID();

    private static final UUID FAMILIA_ID =
        UUID.randomUUID();

    private static final Instant AHORA =
        Instant.parse("2026-11-29T15:00:00Z");

    private static final String TOKEN =
        "A".repeat(43);

    private AuthResult authentication;

    private RefreshTokenResult refreshToken;

    @BeforeEach
    void prepararPrueba() {

        authentication = new AuthResult(
            USUARIO_ID,
            "rotation-test@example.com",
            Set.of(Rol.ESTUDIANTE),
            AuthOrigen.LOCAL,
            false
        );

        refreshToken = new RefreshTokenResult(
            USUARIO_ID,
            FAMILIA_ID,
            TOKEN,
            AHORA,
            AHORA.plus(Duration.ofHours(8))
        );
    }

    @Test
    @DisplayName("Debe construir una rotacion exitosa")
    void debeConstruirRotacionExitosa() {

        RefreshTokenRotationResult resultado =
            RefreshTokenRotationResult.exitoso(
                authentication,
                refreshToken
            );

        assertAll(
            () -> assertTrue(
                resultado.esExitoso()
            ),
            () -> assertEquals(
                RefreshTokenRotationStatus.EXITOSO,
                resultado.status()
            ),
            () -> assertSame(
                authentication,
                resultado.authentication()
            ),
            () -> assertSame(
                refreshToken,
                resultado.refreshToken()
            ),
            () -> assertFalse(
                resultado.detectoReutilizacion()
            )
        );
    }

    @ParameterizedTest
    @EnumSource(
        value = RefreshTokenRotationStatus.class,
        names = {"EXITOSO"},
        mode = EnumSource.Mode.EXCLUDE
    )
    @DisplayName("Los resultados fallidos no deben contener credenciales")
    void debeConstruirRotacionFallida(
        RefreshTokenRotationStatus status
    ) {

        RefreshTokenRotationResult resultado =
            RefreshTokenRotationResult.fallido(
                status
            );

        assertAll(
            () -> assertEquals(
                status,
                resultado.status()
            ),
            () -> assertFalse(
                resultado.esExitoso()
            ),
            () -> assertNull(
                resultado.authentication()
            ),
            () -> assertNull(
                resultado.refreshToken()
            )
        );
    }

    @Test
    @DisplayName("Debe identificar la reutilizacion de tokens")
    void debeDetectarReutilizacion() {

        RefreshTokenRotationResult resultado =
            RefreshTokenRotationResult.fallido(
                RefreshTokenRotationStatus.TOKEN_REUTILIZADO
            );

        assertAll(
            () -> assertTrue(
                resultado.detectoReutilizacion()
            ),
            () -> assertFalse(
                resultado.esExitoso()
            )
        );
    }

    @ParameterizedTest
    @EnumSource(
        value = RefreshTokenRotationStatus.class,
        names = {
            "EXITOSO",
            "TOKEN_REUTILIZADO"
        },
        mode = EnumSource.Mode.EXCLUDE
    )
    @DisplayName("Otros rechazos no deben identificarse como reutilizacion")
    void noDebeConfundirOtrosRechazos(
        RefreshTokenRotationStatus status
    ) {

        assertFalse(
            RefreshTokenRotationResult
                .fallido(status)
                .detectoReutilizacion()
        );
    }

    @Test
    @DisplayName("Debe impedir un resultado fallido con estado exitoso")
    void debeImpedirEstadoExitosoEnFallo() {

        assertThrows(
            IllegalArgumentException.class,
            () -> RefreshTokenRotationResult.fallido(
                RefreshTokenRotationStatus.EXITOSO
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar estados nulos")
    void debeRechazarEstadoNulo() {

        assertThrows(
            NullPointerException.class,
            () -> new RefreshTokenRotationResult(
                null,
                null,
                null
            )
        );
    }

    @Test
    @DisplayName("Debe impedir exitos sin autenticacion")
    void debeImpedirExitoSinAutenticacion() {

        assertThrows(
            RuntimeException.class,
            () -> RefreshTokenRotationResult.exitoso(
                null,
                refreshToken
            )
        );
    }

    @Test
    @DisplayName("Debe impedir exitos sin refresh token")
    void debeImpedirExitoSinToken() {

        assertThrows(
            RuntimeException.class,
            () -> RefreshTokenRotationResult.exitoso(
                authentication,
                null
            )
        );
    }

    @Test
    @DisplayName("Debe impedir credenciales en resultados fallidos")
    void debeImpedirCredencialesEnFallo() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new RefreshTokenRotationResult(
                RefreshTokenRotationStatus.TOKEN_INVALIDO,
                authentication,
                refreshToken
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar resultados de usuarios diferentes")
    void debeRechazarUsuariosDiferentes() {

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
            () -> RefreshTokenRotationResult.exitoso(
                authentication,
                tokenAjeno
            )
        );
    }

    @Test
    @DisplayName("No debe exponer informacion sensible")
    void noDebeExponerInformacionSensible() {

        RefreshTokenRotationResult resultado =
            RefreshTokenRotationResult.exitoso(
                authentication,
                refreshToken
            );

        assertAll(
            () -> assertFalse(
                resultado.toString().contains(TOKEN)
            ),
            () -> assertFalse(
                resultado.toString().contains(
                    authentication.correo()
                )
            )
        );
    }
}
