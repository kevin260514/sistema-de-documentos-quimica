
package ec.edu.uce.fq.pasantias.auth.jwt;

import ec.edu.uce.fq.pasantias.config.AppProperties;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.MethodSource;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtClaimsValidatorTest {

    private static final String ISSUER =
        "pasantias-fq-test";

    private static final String AUDIENCE =
        "pasantias-fq-api-test";

    private static final String SUBJECT =
        "550e8400-e29b-41d4-a716-446655440000";

    private static final String JWT_ID =
        "c85988e3-674f-4d56-a496-9df42e49bc82";

    private static final Instant NOW =
        Instant.parse("2026-11-29T12:00:00Z");

    private JwtClaimsValidator validator;

    private Map<String, Object> headers;

    private Map<String, Object> claims;

    @BeforeEach
    void setUp() {

        Clock clock = Clock.fixed(
            NOW,
            ZoneOffset.UTC
        );

        AppProperties.Jwt properties =
            new AppProperties.Jwt(
                "unused-test-secret",
                15,
                ISSUER,
                AUDIENCE
            );

        validator = new JwtClaimsValidator(
            properties,
            clock
        );

        headers = new HashMap<>();

        headers.put(
            JwtClaims.HEADER_ALGORITHM,
            JwtClaims.ALGORITHM
        );

        headers.put(
            JwtClaims.HEADER_TYPE,
            JwtClaims.TOKEN_TYPE
        );

        claims = new HashMap<>();

        claims.put(JwtClaims.SUBJECT, SUBJECT);
        claims.put(JwtClaims.ISSUER, ISSUER);
        claims.put(JwtClaims.AUDIENCE, List.of(AUDIENCE));
        claims.put(JwtClaims.ISSUED_AT, NOW);
        claims.put(JwtClaims.EXPIRES_AT, NOW.plusSeconds(900));
        claims.put(JwtClaims.JWT_ID, JWT_ID);
        claims.put(JwtClaims.ROLES, List.of("ESTUDIANTE"));
        claims.put(JwtClaims.AUTH_ORIGIN, "LOCAL");
        claims.put(JwtClaims.PASSWORD_CHANGE_REQUIRED, false);
    }

    @Test
    void debeAceptarTokenValido() {

        assertValid();
    }

    @Test
    void debeRechazarTokenNulo() {

        assertTrue(
            validator.validate(null).hasErrors()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "none",
        "HS384",
        "HS512",
        "RS256",
        "ES256",
        "hs256",
        ""
    })
    void debeRechazarAlgoritmosInvalidos(
        String algorithm
    ) {

        headers.put(
            JwtClaims.HEADER_ALGORITHM,
            algorithm
        );

        assertInvalid();
    }

    @Test
    void debeRechazarAlgoritmoAusente() {

        headers.remove(
            JwtClaims.HEADER_ALGORITHM
        );

        assertInvalid();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "JWT",
        "jwt",
        "refresh+jwt",
        "Bearer",
        "AT+JWT",
        ""
    })
    void debeRechazarTiposDeTokenInvalidos(
        String type
    ) {

        headers.put(
            JwtClaims.HEADER_TYPE,
            type
        );

        assertInvalid();
    }

    @Test
    void debeRechazarTipoDeTokenAusente() {

        headers.remove(
            JwtClaims.HEADER_TYPE
        );

        assertInvalid();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "sub",
        "iss",
        "aud",
        "iat",
        "exp",
        "jti",
        "roles",
        "auth_origin",
        "password_change_required"
    })
    void debeRechazarClaimsObligatoriosAusentes(
        String claim
    ) {

        claims.remove(claim);

        assertInvalid();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "sub",
        "iss",
        "aud",
        "iat",
        "exp",
        "jti",
        "roles",
        "auth_origin",
        "password_change_required"
    })
    void debeRechazarClaimsObligatoriosNulos(
        String claim
    ) {

        claims.put(claim, null);

        assertInvalid();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        " ",
        "uuid-invalido",
        "1-1-1-1-1",
        "550e8400-e29b-41d4-a716",
        "550e8400-e29b-41d4-a716-446655440000 "
    })
    void debeRechazarSubjectInvalido(
        String subject
    ) {

        claims.put(
            JwtClaims.SUBJECT,
            subject
        );

        assertInvalid();
    }

    @Test
    void debeRechazarSubjectNumerico() {

        claims.put(
            JwtClaims.SUBJECT,
            12345
        );

        assertInvalid();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        " ",
        "identificador-invalido",
        "1-1-1-1-1"
    })
    void debeRechazarJwtIdInvalido(
        String identifier
    ) {

        claims.put(
            JwtClaims.JWT_ID,
            identifier
        );

        assertInvalid();
    }

    @Test
    void debeRechazarJwtIdNumerico() {

        claims.put(
            JwtClaims.JWT_ID,
            12345
        );

        assertInvalid();
    }

    @Test
    void debeAceptarUuidEnMayusculas() {

        claims.put(
            JwtClaims.SUBJECT,
            SUBJECT.toUpperCase(java.util.Locale.ROOT)
        );

        claims.put(
            JwtClaims.JWT_ID,
            JWT_ID.toUpperCase(java.util.Locale.ROOT)
        );

        assertValid();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "otro-emisor",
        "pasantias-fq",
        "PASANTIAS-FQ-TEST",
        "pasantias-fq-test "
    })
    void debeRechazarEmisorIncorrecto(
        String issuer
    ) {

        claims.put(
            JwtClaims.ISSUER,
            issuer
        );

        assertInvalid();
    }

    @Test
    void debeRechazarEmisorNumerico() {

        claims.put(
            JwtClaims.ISSUER,
            123
        );

        assertInvalid();
    }

    @Test
    void debeRechazarAudienciaIncorrecta() {

        claims.put(
            JwtClaims.AUDIENCE,
            List.of("otra-api")
        );

        assertInvalid();
    }

    @Test
    void debeRechazarAudienciaVacia() {

        claims.put(
            JwtClaims.AUDIENCE,
            List.of()
        );

        assertInvalid();
    }

    @Test
    void debeRechazarMultiplesAudiencias() {

        claims.put(
            JwtClaims.AUDIENCE,
            List.of(
                AUDIENCE,
                "otra-api"
            )
        );

        assertInvalid();
    }

    @Test
    void debeRechazarAudienciasDuplicadas() {

        claims.put(
            JwtClaims.AUDIENCE,
            List.of(
                AUDIENCE,
                AUDIENCE
            )
        );

        assertInvalid();
    }

    @Test
    void debeRechazarAudienciaComoString() {

        claims.put(
            JwtClaims.AUDIENCE,
            AUDIENCE
        );

        assertInvalid();
    }

    @Test
    void debeRechazarAudienciaNumerica() {

        claims.put(
            JwtClaims.AUDIENCE,
            List.of(123)
        );

        assertInvalid();
    }

    @Test
    void debeAceptarEmisionEnInstanteActual() {

        claims.put(
            JwtClaims.ISSUED_AT,
            NOW
        );

        assertValid();
    }

    @Test
    void debeRechazarEmisionFutura() {

        claims.put(
            JwtClaims.ISSUED_AT,
            NOW.plusSeconds(1)
        );

        assertInvalid();
    }

    @Test
    void debeRechazarEmisionConTipoIncorrecto() {

        claims.put(
            JwtClaims.ISSUED_AT,
            NOW.toString()
        );

        assertInvalid();
    }

    @Test
    void debeRechazarExpiracionConTipoIncorrecto() {

        claims.put(
            JwtClaims.EXPIRES_AT,
            NOW.plusSeconds(900).toString()
        );

        assertInvalid();
    }

    @Test
    void debeAceptarTokenAntesDeExpirar() {

        claims.put(
            JwtClaims.ISSUED_AT,
            NOW.minusSeconds(899)
        );

        claims.put(
            JwtClaims.EXPIRES_AT,
            NOW.plusSeconds(1)
        );

        assertValid();
    }

    @Test
    void debeAceptarTokenUnNanosegundoAntesDeExpirar() {

        claims.put(
            JwtClaims.ISSUED_AT,
            NOW.minusSeconds(899)
        );

        claims.put(
            JwtClaims.EXPIRES_AT,
            NOW.plusNanos(1)
        );

        assertValid();
    }

    @Test
    void debeRechazarTokenEnInstanteExactoDeExpiracion() {

        claims.put(
            JwtClaims.ISSUED_AT,
            NOW.minusSeconds(900)
        );

        claims.put(
            JwtClaims.EXPIRES_AT,
            NOW
        );

        assertInvalid();
    }

    @Test
    void debeRechazarTokenExpirado() {

        claims.put(
            JwtClaims.ISSUED_AT,
            NOW.minusSeconds(901)
        );

        claims.put(
            JwtClaims.EXPIRES_AT,
            NOW.minusSeconds(1)
        );

        assertInvalid();
    }

    @Test
    void debeRechazarExpiracionAnteriorALaEmision() {

        claims.put(
            JwtClaims.EXPIRES_AT,
            NOW.minusSeconds(1)
        );

        assertInvalid();
    }

    @Test
    void debeRechazarExpiracionIgualALaEmision() {

        claims.put(
            JwtClaims.EXPIRES_AT,
            NOW
        );

        assertInvalid();
    }

    @Test
    void debeAceptarDuracionDe15Minutos() {

        claims.put(
            JwtClaims.EXPIRES_AT,
            NOW.plusSeconds(900)
        );

        assertValid();
    }

    @Test
    void debeAceptarDuracionInferiorAlMaximo() {

        claims.put(
            JwtClaims.EXPIRES_AT,
            NOW.plusSeconds(300)
        );

        assertValid();
    }

    @ParameterizedTest
    @ValueSource(longs = {
        901,
        1800,
        3600,
        86400
    })
    void debeRechazarDuracionesSuperioresAlMaximo(
        long seconds
    ) {

        claims.put(
            JwtClaims.EXPIRES_AT,
            NOW.plusSeconds(seconds)
        );

        assertInvalid();
    }

    @Test
    void debeRechazarDuracionSuperiorPorUnNanosegundo() {

        claims.put(
            JwtClaims.EXPIRES_AT,
            NOW.plusSeconds(900).plusNanos(1)
        );

        assertInvalid();
    }

    @Test
    void debeAceptarTokenSinNotBefore() {

        claims.remove(
            JwtClaims.NOT_BEFORE
        );

        assertValid();
    }

    @Test
    void debeAceptarNotBeforeAnteriorAlInstanteActual() {

        claims.put(
            JwtClaims.NOT_BEFORE,
            NOW.minusSeconds(1)
        );

        assertValid();
    }

    @Test
    void debeAceptarNotBeforeEnInstanteActual() {

        claims.put(
            JwtClaims.NOT_BEFORE,
            NOW
        );

        assertValid();
    }

    @Test
    void debeRechazarNotBeforeFuturo() {

        claims.put(
            JwtClaims.NOT_BEFORE,
            NOW.plusSeconds(1)
        );

        assertInvalid();
    }

    @Test
    void debeRechazarNotBeforeIgualALaExpiracion() {

        claims.put(
            JwtClaims.NOT_BEFORE,
            NOW.plusSeconds(900)
        );

        assertInvalid();
    }

    @Test
    void debeRechazarNotBeforePosteriorALaExpiracion() {

        claims.put(
            JwtClaims.NOT_BEFORE,
            NOW.plusSeconds(901)
        );

        assertInvalid();
    }

    @Test
    void debeRechazarNotBeforeConTipoIncorrecto() {

        claims.put(
            JwtClaims.NOT_BEFORE,
            NOW.toString()
        );

        assertInvalid();
    }

    @Test
    void debeRechazarNotBeforeNulo() {

        claims.put(
            JwtClaims.NOT_BEFORE,
            null
        );

        assertInvalid();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "ESTUDIANTE",
        "SECRETARIO",
        "SUBDECANO",
        "ADMIN"
    })
    void debeAceptarCadaRolPermitido(
        String role
    ) {

        claims.put(
            JwtClaims.ROLES,
            List.of(role)
        );

        assertValid();
    }

    @Test
    void debeAceptarMultiplesRolesValidos() {

        claims.put(
            JwtClaims.ROLES,
            List.of(
                "ESTUDIANTE",
                "SECRETARIO",
                "SUBDECANO",
                "ADMIN"
            )
        );

        assertValid();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        " ",
        "SUPERADMIN",
        "USER",
        "ROLE_ADMIN",
        "admin",
        "ADMIN ",
        " ADMIN"
    })
    void debeRechazarRolesInvalidos(
        String role
    ) {

        claims.put(
            JwtClaims.ROLES,
            List.of(role)
        );

        assertInvalid();
    }

    @Test
    void debeRechazarRolDesconocidoJuntoARolValido() {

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

    @Test
    void debeRechazarRolNulo() {

        claims.put(
            JwtClaims.ROLES,
            java.util.Arrays.asList(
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
    void debeAceptarOrigenLocal() {

        claims.put(
            JwtClaims.AUTH_ORIGIN,
            "LOCAL"
        );

        assertValid();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        " ",
        "OIDC",
        "LDAP",
        "EXTERNAL",
        "local",
        "LOCAL "
    })
    void debeRechazarOrigenInvalido(
        String origin
    ) {

        claims.put(
            JwtClaims.AUTH_ORIGIN,
            origin
        );

        assertInvalid();
    }

    @Test
    void debeRechazarOrigenNumerico() {

        claims.put(
            JwtClaims.AUTH_ORIGIN,
            123
        );

        assertInvalid();
    }

    @Test
    void debeAceptarCambioObligatorioDePassword() {

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            true
        );

        assertValid();
    }

    @Test
    void debeAceptarPasswordSinCambioObligatorio() {

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            false
        );

        assertValid();
    }

    @ParameterizedTest
    @MethodSource("invalidPasswordChangeValues")
    void debeRechazarIndicadorPasswordNoBooleano(
        Object value
    ) {

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            value
        );

        assertInvalid();
    }

    static Stream<Object> invalidPasswordChangeValues() {

        return Stream.of(
            "true",
            "false",
            "1",
            "",
            1,
            0,
            List.of(true),
            Map.of("required", true)
        );
    }

    @Test
    void debeAceptarClaimsAdicionalesNoUtilizados() {

        claims.put(
            "custom_claim",
            "custom_value"
        );

        assertValid();
    }

    @Test
    void debeDevolverErrorGenerico() {

        claims.put(
            JwtClaims.ISSUER,
            "emisor-incorrecto-confidencial"
        );

        OAuth2TokenValidatorResult result =
            validator.validate(crearJwt());

        assertTrue(result.hasErrors());

        assertEquals(
            1,
            result.getErrors().size()
        );

        var error = result.getErrors()
            .iterator()
            .next();

        assertEquals(
            "invalid_token",
            error.getErrorCode()
        );

        assertEquals(
            "Token de acceso invalido",
            error.getDescription()
        );

        assertFalse(
            error.getDescription().contains(
                "emisor-incorrecto-confidencial"
            )
        );
    }

    @Test
    void debeRechazarPropiedadesNulas() {

        assertThrows(
            NullPointerException.class,
            () -> new JwtClaimsValidator(
                null,
                Clock.systemUTC()
            )
        );
    }

    @Test
    void debeRechazarClockNulo() {

        AppProperties.Jwt properties =
            new AppProperties.Jwt(
                "unused",
                15,
                ISSUER,
                AUDIENCE
            );

        assertThrows(
            NullPointerException.class,
            () -> new JwtClaimsValidator(
                properties,
                null
            )
        );
    }

    @Test
    void debeRechazarIssuerNuloEnConstructor() {

        AppProperties.Jwt properties =
            new AppProperties.Jwt(
                "unused",
                15,
                null,
                AUDIENCE
            );

        assertThrows(
            NullPointerException.class,
            () -> new JwtClaimsValidator(
                properties,
                Clock.systemUTC()
            )
        );
    }

    @Test
    void debeRechazarAudienceNulaEnConstructor() {

        AppProperties.Jwt properties =
            new AppProperties.Jwt(
                "unused",
                15,
                ISSUER,
                null
            );

        assertThrows(
            NullPointerException.class,
            () -> new JwtClaimsValidator(
                properties,
                Clock.systemUTC()
            )
        );
    }

    private Jwt crearJwt() {

        Jwt jwt = mock(Jwt.class);

        when(jwt.getHeaders())
            .thenReturn(headers);

        when(jwt.getClaims())
            .thenReturn(claims);

        return jwt;
    }

    private void assertValid() {

        OAuth2TokenValidatorResult result =
            validator.validate(crearJwt());

        assertFalse(result.hasErrors());

        assertTrue(
            result.getErrors().isEmpty()
        );
    }

    private void assertInvalid() {

        OAuth2TokenValidatorResult result =
            validator.validate(crearJwt());

        assertTrue(result.hasErrors());

        assertFalse(
            result.getErrors().isEmpty()
        );

        assertTrue(
            result.getErrors()
                .stream()
                .allMatch(error ->
                    "invalid_token".equals(
                        error.getErrorCode()
                    )
                )
        );
    }
}
