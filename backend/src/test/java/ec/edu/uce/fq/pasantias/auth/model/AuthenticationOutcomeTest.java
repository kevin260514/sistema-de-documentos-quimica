
package ec.edu.uce.fq.pasantias.auth.model;

import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AuthenticationOutcomeTest {

    private static final UUID USUARIO_ID =
        UUID.fromString(
            "00000000-0000-4000-8000-000000000001"
        );

    private static final String CORREO =
        "usuario@example.com";

    @Test
    @DisplayName("Debe crear un resultado exitoso")
    void debeCrearResultadoExitoso() {

        AuthResult authResult = crearAuthResult();

        AuthenticationOutcome outcome =
            AuthenticationOutcome.success(authResult);

        assertAll(
            () -> assertTrue(outcome.isSuccess()),
            () -> assertEquals(
                AuthenticationStatus.SUCCESS,
                outcome.getStatus()
            ),
            () -> assertTrue(
                outcome.getResult().isPresent()
            ),
            () -> assertSame(
                authResult,
                outcome.getResult().orElseThrow()
            )
        );
    }

    @ParameterizedTest
    @EnumSource(
        value = AuthenticationStatus.class,
        names = {"SUCCESS"},
        mode = EnumSource.Mode.EXCLUDE
    )
    @DisplayName("Debe representar correctamente cada estado de rechazo")
    void debeRepresentarEstadosDeRechazo(
        AuthenticationStatus status
    ) {

        AuthenticationOutcome outcome =
            AuthenticationOutcome.failure(status);

        assertAll(
            () -> assertFalse(outcome.isSuccess()),
            () -> assertEquals(
                status,
                outcome.getStatus()
            ),
            () -> assertTrue(
                outcome.getResult().isEmpty()
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar un resultado exitoso nulo")
    void debeRechazarResultadoExitosoNulo() {

        assertThrows(
            NullPointerException.class,
            () -> AuthenticationOutcome.success(null)
        );
    }

    @Test
    @DisplayName("Debe rechazar un estado de error nulo")
    void debeRechazarEstadoNulo() {

        assertThrows(
            NullPointerException.class,
            () -> AuthenticationOutcome.failure(null)
        );
    }

    @Test
    @DisplayName("No debe permitir SUCCESS como estado de rechazo")
    void noDebePermitirSuccessComoRechazo() {

        assertThrows(
            IllegalArgumentException.class,
            () -> AuthenticationOutcome.failure(
                AuthenticationStatus.SUCCESS
            )
        );
    }

    @Test
    @DisplayName("Debe conservar la identidad del usuario autenticado")
    void debeConservarIdentidadUsuario() {

        AuthenticationOutcome outcome =
            AuthenticationOutcome.success(
                crearAuthResult()
            );

        AuthResult resultado =
            outcome.getResult().orElseThrow();

        assertAll(
            () -> assertEquals(
                USUARIO_ID,
                resultado.usuarioId()
            ),
            () -> assertEquals(
                CORREO,
                resultado.correo()
            ),
            () -> assertEquals(
                AuthOrigen.LOCAL,
                resultado.authOrigen()
            )
        );
    }

    @Test
    @DisplayName("Debe conservar los roles del usuario autenticado")
    void debeConservarRolesUsuario() {

        AuthenticationOutcome outcome =
            AuthenticationOutcome.success(
                crearAuthResult()
            );

        AuthResult resultado =
            outcome.getResult().orElseThrow();

        assertEquals(
            Set.of(Rol.ESTUDIANTE),
            resultado.roles()
        );
    }

    @Test
    @DisplayName("Debe conservar el cambio obligatorio de contrasena")
    void debeConservarCambioObligatorio() {

        AuthenticationOutcome outcome =
            AuthenticationOutcome.success(
                crearAuthResult()
            );

        AuthResult resultado =
            outcome.getResult().orElseThrow();

        assertTrue(
            resultado.debeCambiarPassword()
        );
    }

    @Test
    @DisplayName("No debe permitir modificar los roles del resultado")
    void noDebePermitirModificarRoles() {

        AuthenticationOutcome outcome =
            AuthenticationOutcome.success(
                crearAuthResult()
            );

        AuthResult resultado =
            outcome.getResult().orElseThrow();

        assertThrows(
            UnsupportedOperationException.class,
            () -> resultado.roles().add(Rol.ADMIN)
        );
    }

    @Test
    @DisplayName("No debe exponer informacion personal mediante toString")
    void noDebeExponerInformacionPersonal() {

        AuthenticationOutcome outcome =
            AuthenticationOutcome.success(
                crearAuthResult()
            );

        String representacion = outcome.toString();

        assertAll(
            () -> assertFalse(
                representacion.contains(CORREO)
            ),
            () -> assertFalse(
                representacion.contains(
                    USUARIO_ID.toString()
                )
            ),
            () -> assertFalse(
                representacion.contains("ESTUDIANTE")
            ),
            () -> assertEquals(
                "AuthenticationOutcome[REDACTED]",
                representacion
            )
        );
    }

    @ParameterizedTest
    @EnumSource(
        value = AuthenticationStatus.class,
        names = {"SUCCESS"},
        mode = EnumSource.Mode.EXCLUDE
    )
    @DisplayName("No debe exponer estados internos mediante toString")
    void noDebeExponerEstadosInternos(
        AuthenticationStatus status
    ) {

        AuthenticationOutcome outcome =
            AuthenticationOutcome.failure(status);

        assertAll(
            () -> assertFalse(
                outcome.toString().contains(status.name())
            ),
            () -> assertEquals(
                "AuthenticationOutcome[REDACTED]",
                outcome.toString()
            )
        );
    }

    // Metodo auxiliar

    private AuthResult crearAuthResult() {

        return new AuthResult(
            USUARIO_ID,
            CORREO,
            Set.of(Rol.ESTUDIANTE),
            AuthOrigen.LOCAL,
            true
        );
    }
}
