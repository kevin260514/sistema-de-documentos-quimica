
package ec.edu.uce.fq.pasantias.auth.model;

import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AuthResultTest {

    private static final UUID USUARIO_ID =
        UUID.fromString(
            "00000000-0000-4000-8000-000000000001"
        );

    private static final String CORREO =
        "usuario@example.com";

    @Test
    @DisplayName("Debe crear un resultado de autenticacion valido")
    void debeCrearResultadoValido() {

        AuthResult resultado =
            crearResultado(Set.of(Rol.ESTUDIANTE));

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
                Set.of(Rol.ESTUDIANTE),
                resultado.roles()
            ),
            () -> assertEquals(
                AuthOrigen.LOCAL,
                resultado.authOrigen()
            ),
            () -> assertTrue(
                resultado.debeCambiarPassword()
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar un identificador nulo")
    void debeRechazarIdentificadorNulo() {

        assertThrows(
            NullPointerException.class,
            () -> new AuthResult(
                null,
                CORREO,
                Set.of(Rol.ESTUDIANTE),
                AuthOrigen.LOCAL,
                true
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar un correo nulo")
    void debeRechazarCorreoNulo() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new AuthResult(
                USUARIO_ID,
                null,
                Set.of(Rol.ESTUDIANTE),
                AuthOrigen.LOCAL,
                true
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar un correo en blanco")
    void debeRechazarCorreoEnBlanco() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new AuthResult(
                USUARIO_ID,
                "   ",
                Set.of(Rol.ESTUDIANTE),
                AuthOrigen.LOCAL,
                true
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una coleccion de roles nula")
    void debeRechazarRolesNulos() {

        assertThrows(
            NullPointerException.class,
            () -> crearResultado(null)
        );
    }

    @Test
    @DisplayName("Debe rechazar un proveedor de autenticacion nulo")
    void debeRechazarOrigenNulo() {

        assertThrows(
            NullPointerException.class,
            () -> new AuthResult(
                USUARIO_ID,
                CORREO,
                Set.of(Rol.ESTUDIANTE),
                null,
                true
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar elementos nulos en los roles")
    void debeRechazarRolNulo() {

        Set<Rol> roles = new HashSet<>();

        roles.add(null);

        assertThrows(
            NullPointerException.class,
            () -> crearResultado(roles)
        );
    }

    @Test
    @DisplayName("Debe proteger la coleccion original de roles")
    void debeCrearCopiaDefensivaRoles() {

        Set<Rol> rolesOriginales =
            new HashSet<>();

        rolesOriginales.add(Rol.ESTUDIANTE);

        AuthResult resultado =
            crearResultado(rolesOriginales);

        rolesOriginales.add(Rol.ADMIN);

        assertEquals(
            Set.of(Rol.ESTUDIANTE),
            resultado.roles()
        );
    }

    @Test
    @DisplayName("Debe impedir modificaciones directas de los roles")
    void debeImpedirModificacionRoles() {

        AuthResult resultado =
            crearResultado(Set.of(Rol.ESTUDIANTE));

        assertThrows(
            UnsupportedOperationException.class,
            () -> resultado.roles().add(Rol.ADMIN)
        );
    }

    @Test
    @DisplayName("Debe conservar multiples roles")
    void debeConservarMultiplesRoles() {

        Set<Rol> roles = Set.of(
            Rol.SECRETARIO,
            Rol.ADMIN
        );

        AuthResult resultado =
            crearResultado(roles);

        assertEquals(
            roles,
            resultado.roles()
        );
    }

    @Test
    @DisplayName("Debe representar una identidad sin roles asignados")
    void debePermitirColeccionVacia() {

        AuthResult resultado =
            crearResultado(Set.of());

        assertTrue(
            resultado.roles().isEmpty()
        );
    }

    @Test
    @DisplayName("Debe conservar el estado de cambio de contrasena")
    void debeConservarEstadoPassword() {

        AuthResult resultado = new AuthResult(
            USUARIO_ID,
            CORREO,
            Set.of(Rol.ESTUDIANTE),
            AuthOrigen.LOCAL,
            false
        );

        assertFalse(
            resultado.debeCambiarPassword()
        );
    }

    @Test
    @DisplayName("No debe exponer informacion personal mediante toString")
    void noDebeExponerInformacionPersonal() {

        AuthResult resultado =
            crearResultado(Set.of(Rol.ESTUDIANTE));

        String representacion =
            resultado.toString();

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
                "AuthResult[REDACTED]",
                representacion
            )
        );
    }

    private AuthResult crearResultado(Set<Rol> roles) {

        return new AuthResult(
            USUARIO_ID,
            CORREO,
            roles,
            AuthOrigen.LOCAL,
            true
        );
    }
}
