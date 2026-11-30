
package ec.edu.uce.fq.pasantias.auth.jwt;

import ec.edu.uce.fq.pasantias.usuario.Rol;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtAuthorityConverterTest {

    private JwtAuthorityConverter converter;

    private Map<String, Object> claims;

    @BeforeEach
    void setUp() {

        converter = new JwtAuthorityConverter();

        claims = new HashMap<>();

        claims.put(
            JwtClaims.ROLES,
            List.of("ESTUDIANTE")
        );

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            false
        );
    }

    @ParameterizedTest
    @EnumSource(Rol.class)
    void debeConvertirCadaRolPermitido(Rol role) {

        claims.put(
            JwtClaims.ROLES,
            List.of(role.name())
        );

        Collection<GrantedAuthority> authorities =
            converter.convert(crearJwt());

        assertEquals(
            Set.of("ROLE_" + role.name()),
            obtenerNombres(authorities)
        );
    }

    @Test
    void debeConvertirMultiplesRoles() {

        claims.put(
            JwtClaims.ROLES,
            List.of(
                "ESTUDIANTE",
                "SECRETARIO",
                "SUBDECANO",
                "ADMIN"
            )
        );

        Collection<GrantedAuthority> authorities =
            converter.convert(crearJwt());

        assertEquals(
            Set.of(
                "ROLE_ESTUDIANTE",
                "ROLE_SECRETARIO",
                "ROLE_SUBDECANO",
                "ROLE_ADMIN"
            ),
            obtenerNombres(authorities)
        );

        assertEquals(
            4,
            authorities.size()
        );
    }

    @Test
    void noDebeConcederAutoridadesAdicionales() {

        Collection<GrantedAuthority> authorities =
            converter.convert(crearJwt());

        assertEquals(
            Set.of("ROLE_ESTUDIANTE"),
            obtenerNombres(authorities)
        );

        assertFalse(
            obtenerNombres(authorities)
                .contains("ROLE_ADMIN")
        );
    }

    @Test
    void debeConservarOrdenDeAutoridades() {

        claims.put(
            JwtClaims.ROLES,
            List.of(
                "SECRETARIO",
                "ADMIN",
                "ESTUDIANTE"
            )
        );

        Collection<GrantedAuthority> authorities =
            converter.convert(crearJwt());

        List<String> names = authorities.stream()
            .map(GrantedAuthority::getAuthority)
            .toList();

        assertEquals(
            List.of(
                "ROLE_SECRETARIO",
                "ROLE_ADMIN",
                "ROLE_ESTUDIANTE"
            ),
            names
        );
    }

    @Test
    void debeDevolverAutoridadesInmutables() {

        Collection<GrantedAuthority> authorities =
            converter.convert(crearJwt());

        assertThrows(
            UnsupportedOperationException.class,
            authorities::clear
        );
    }

    @ParameterizedTest
    @EnumSource(Rol.class)
    void debeEliminarAutoridadesCuandoRequiereCambioPassword(
        Rol role
    ) {

        claims.put(
            JwtClaims.ROLES,
            List.of(role.name())
        );

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            true
        );

        assertTrue(
            converter.convert(crearJwt()).isEmpty()
        );
    }

    @Test
    void debeEliminarTodasLasAutoridadesConCambioObligatorio() {

        claims.put(
            JwtClaims.ROLES,
            List.of(
                "ESTUDIANTE",
                "SECRETARIO",
                "SUBDECANO",
                "ADMIN"
            )
        );

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            true
        );

        assertTrue(
            converter.convert(crearJwt()).isEmpty()
        );
    }

    @Test
    void debeConservarAutoridadesSinCambioObligatorio() {

        claims.put(
            JwtClaims.ROLES,
            List.of("ADMIN")
        );

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            false
        );

        assertEquals(
            Set.of("ROLE_ADMIN"),
            obtenerNombres(
                converter.convert(crearJwt())
            )
        );
    }

    @Test
    void debeRechazarJwtNulo() {

        assertThrows(
            InvalidBearerTokenException.class,
            () -> converter.convert(null)
        );
    }

    @Test
    void debeRechazarRolesAusentes() {

        claims.remove(JwtClaims.ROLES);

        assertInvalid();
    }

    @Test
    void debeRechazarRolesNulos() {

        claims.put(
            JwtClaims.ROLES,
            null
        );

        assertInvalid();
    }

    @Test
    void debeRechazarRolesVacios() {

        claims.put(
            JwtClaims.ROLES,
            List.of()
        );

        assertInvalid();
    }

    @Test
    void debeRechazarRolesDuplicados() {

        claims.put(
            JwtClaims.ROLES,
            List.of(
                "ADMIN",
                "ADMIN"
            )
        );

        assertInvalid();
    }

    @Test
    void debeRechazarCantidadExcesivaDeRoles() {

        claims.put(
            JwtClaims.ROLES,
            List.of(
                "ESTUDIANTE",
                "SECRETARIO",
                "SUBDECANO",
                "ADMIN",
                "ADMIN"
            )
        );

        assertInvalid();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        " ",
        "SUPERADMIN",
        "USER",
        "ROLE_ADMIN",
        "ROLE_ESTUDIANTE",
        "admin",
        "ADMIN ",
        " ADMIN"
    })
    void debeRechazarRolesInvalidos(String role) {

        claims.put(
            JwtClaims.ROLES,
            List.of(role)
        );

        assertInvalid();
    }

    @Test
    void debeRechazarRolInvalidoJuntoARolValido() {

        claims.put(
            JwtClaims.ROLES,
            List.of(
                "ESTUDIANTE",
                "SUPERADMIN"
            )
        );

        assertInvalid();
    }

    @Test
    void debeRechazarRolNulo() {

        claims.put(
            JwtClaims.ROLES,
            Arrays.asList(
                "ESTUDIANTE",
                null
            )
        );

        assertInvalid();
    }

    @Test
    void debeRechazarRolNumerico() {

        claims.put(
            JwtClaims.ROLES,
            List.of(123)
        );

        assertInvalid();
    }

    @Test
    void debeRechazarRolBooleano() {

        claims.put(
            JwtClaims.ROLES,
            List.of(true)
        );

        assertInvalid();
    }

    @Test
    void debeRechazarRolesComoString() {

        claims.put(
            JwtClaims.ROLES,
            "ADMIN"
        );

        assertInvalid();
    }

    @Test
    void debeRechazarRolesComoMapa() {

        claims.put(
            JwtClaims.ROLES,
            Map.of("role", "ADMIN")
        );

        assertInvalid();
    }

    @Test
    void debeRechazarIndicadorPasswordAusente() {

        claims.remove(
            JwtClaims.PASSWORD_CHANGE_REQUIRED
        );

        assertInvalid();
    }

    @Test
    void debeRechazarIndicadorPasswordNulo() {

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            null
        );

        assertInvalid();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "true",
        "false",
        "1",
        "0",
        ""
    })
    void debeRechazarIndicadorPasswordComoString(
        String value
    ) {

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            value
        );

        assertInvalid();
    }

    @Test
    void debeRechazarIndicadorPasswordNumerico() {

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            1
        );

        assertInvalid();
    }

    @Test
    void debeRechazarIndicadorPasswordComoColeccion() {

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            List.of(true)
        );

        assertInvalid();
    }

    @Test
    void debeRechazarIndicadorPasswordComoMapa() {

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            Map.of("required", true)
        );

        assertInvalid();
    }

    @Test
    void debeValidarRolesAunqueRequieraCambioPassword() {

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            true
        );

        claims.put(
            JwtClaims.ROLES,
            List.of("SUPERADMIN")
        );

        assertInvalid();
    }

    @Test
    void noDebeAceptarRolesDesdeClaimsAlternativos() {

        claims.put(
            "scope",
            "ADMIN"
        );

        claims.put(
            "authorities",
            List.of("ROLE_ADMIN")
        );

        claims.put(
            "scp",
            List.of("admin")
        );

        Collection<GrantedAuthority> authorities =
            converter.convert(crearJwt());

        assertEquals(
            Set.of("ROLE_ESTUDIANTE"),
            obtenerNombres(authorities)
        );
    }

    @Test
    void debeRechazarClaimsAlternativosSinRolesValidos() {

        claims.remove(JwtClaims.ROLES);

        claims.put(
            "authorities",
            List.of("ROLE_ADMIN")
        );

        assertInvalid();
    }

    @Test
    void debeDevolverErrorGenerico() {

        claims.put(
            JwtClaims.ROLES,
            List.of("rol-invalido-confidencial")
        );

        InvalidBearerTokenException exception =
            assertThrows(
                InvalidBearerTokenException.class,
                () -> converter.convert(crearJwt())
            );

        assertEquals(
            "Token de acceso invalido",
            exception.getMessage()
        );

        assertEquals(
            "invalid_token",
            exception.getError().getErrorCode()
        );

        assertFalse(
            exception.getMessage().contains(
                "rol-invalido-confidencial"
            )
        );
    }

    @Test
    void noDebeModificarClaimsOriginales() {

        Map<String, Object> original =
            new HashMap<>(claims);

        converter.convert(crearJwt());

        assertEquals(
            original,
            claims
        );
    }

    private Jwt crearJwt() {

        Jwt jwt = mock(Jwt.class);

        when(jwt.getClaims())
            .thenReturn(claims);

        return jwt;
    }

    private Set<String> obtenerNombres(
        Collection<GrantedAuthority> authorities
    ) {

        return authorities.stream()
            .map(GrantedAuthority::getAuthority)
            .collect(Collectors.toSet());
    }

    private void assertInvalid() {

        assertThrows(
            InvalidBearerTokenException.class,
            () -> converter.convert(crearJwt())
        );
    }
}
