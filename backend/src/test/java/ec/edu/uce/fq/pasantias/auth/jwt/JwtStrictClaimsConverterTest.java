
package ec.edu.uce.fq.pasantias.auth.jwt;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.security.oauth2.jwt.BadJwtException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtStrictClaimsConverterTest {

    private static final Instant NOW =
        Instant.parse("2026-11-29T12:00:00Z");

    private static final String USER_ID =
        "550e8400-e29b-41d4-a716-446655440000";

    private static final String ISSUER =
        "pasantias-fq-test";

    private static final String AUDIENCE =
        "pasantias-fq-api-test";

    private JwtStrictClaimsConverter converter;

    @BeforeEach
    void setUp() {

        converter = new JwtStrictClaimsConverter();
    }

    @Test
    void debeConvertirClaimsValidos() {

        Map<String, Object> result =
            converter.convert(claimsValidos());

        assertNotNull(result);

        assertEquals(
            USER_ID,
            result.get(JwtClaims.SUBJECT)
        );

        assertEquals(
            ISSUER,
            result.get(JwtClaims.ISSUER)
        );

        assertEquals(
            List.of(AUDIENCE),
            result.get(JwtClaims.AUDIENCE)
        );

        assertEquals(
            NOW,
            result.get(JwtClaims.ISSUED_AT)
        );

        assertEquals(
            NOW.plusSeconds(900),
            result.get(JwtClaims.EXPIRES_AT)
        );

        assertEquals(
            List.of("ESTUDIANTE"),
            result.get(JwtClaims.ROLES)
        );

        assertEquals(
            "LOCAL",
            result.get(JwtClaims.AUTH_ORIGIN)
        );

        assertEquals(
            Boolean.FALSE,
            result.get(
                JwtClaims.PASSWORD_CHANGE_REQUIRED
            )
        );
    }

    @Test
    void debeAceptarFechasComoInstant() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.ISSUED_AT,
            NOW
        );

        claims.put(
            JwtClaims.EXPIRES_AT,
            NOW.plusSeconds(900)
        );

        Map<String, Object> result =
            converter.convert(claims);

        assertEquals(
            NOW,
            result.get(JwtClaims.ISSUED_AT)
        );

        assertEquals(
            NOW.plusSeconds(900),
            result.get(JwtClaims.EXPIRES_AT)
        );
    }

    @Test
    void debeAceptarNotBeforeValido() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.NOT_BEFORE,
            Date.from(NOW)
        );

        Map<String, Object> result =
            converter.convert(claims);

        assertEquals(
            NOW,
            result.get(JwtClaims.NOT_BEFORE)
        );
    }

    @Test
    void debeAceptarAusenciaDeNotBefore() {

        assertDoesNotThrow(
            () -> converter.convert(claimsValidos())
        );
    }

    @Test
    void debeRechazarMapaNulo() {

        assertThrows(
            BadJwtException.class,
            () -> converter.convert(null)
        );
    }

    @Test
    void debeRechazarMapaVacio() {

        assertThrows(
            BadJwtException.class,
            () -> converter.convert(Map.of())
        );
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

        Map<String, Object> claims = claimsValidos();

        claims.remove(claim);

        assertInvalid(claims);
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

        Map<String, Object> claims = claimsValidos();

        claims.put(claim, null);

        assertInvalid(claims);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "sub",
        "iss",
        "jti",
        "auth_origin"
    })
    void debeRechazarClaimsStringComoNumero(
        String claim
    ) {

        Map<String, Object> claims = claimsValidos();

        claims.put(claim, 123);

        assertInvalid(claims);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "sub",
        "iss",
        "jti",
        "auth_origin"
    })
    void debeRechazarClaimsStringComoBooleano(
        String claim
    ) {

        Map<String, Object> claims = claimsValidos();

        claims.put(claim, true);

        assertInvalid(claims);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "sub",
        "iss",
        "jti",
        "auth_origin"
    })
    void debeRechazarClaimsStringVacios(
        String claim
    ) {

        Map<String, Object> claims = claimsValidos();

        claims.put(claim, "");

        assertInvalid(claims);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "sub",
        "iss",
        "jti",
        "auth_origin"
    })
    void debeRechazarClaimsStringEnBlanco(
        String claim
    ) {

        Map<String, Object> claims = claimsValidos();

        claims.put(claim, "   ");

        assertInvalid(claims);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "aud",
        "roles"
    })
    void debeRechazarColeccionesComoString(
        String claim
    ) {

        Map<String, Object> claims = claimsValidos();

        claims.put(claim, "invalid-value");

        assertInvalid(claims);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "aud",
        "roles"
    })
    void debeRechazarColeccionesVacias(
        String claim
    ) {

        Map<String, Object> claims = claimsValidos();

        claims.put(claim, List.of());

        assertInvalid(claims);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "aud",
        "roles"
    })
    void debeRechazarColeccionesConNumeros(
        String claim
    ) {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            claim,
            List.of("valid-value", 123)
        );

        assertInvalid(claims);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "aud",
        "roles"
    })
    void debeRechazarColeccionesConBooleanos(
        String claim
    ) {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            claim,
            List.of("valid-value", true)
        );

        assertInvalid(claims);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "aud",
        "roles"
    })
    void debeRechazarColeccionesConStringsVacios(
        String claim
    ) {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            claim,
            List.of("valid-value", "")
        );

        assertInvalid(claims);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "aud",
        "roles"
    })
    void debeRechazarColeccionesConValoresNulos(
        String claim
    ) {

        Map<String, Object> claims = claimsValidos();

        List<Object> values = new ArrayList<>();

        values.add("valid-value");
        values.add(null);

        claims.put(claim, values);

        assertInvalid(claims);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "iat",
        "exp",
        "nbf"
    })
    void debeRechazarFechasComoString(
        String claim
    ) {

        Map<String, Object> claims = claimsValidos();

        claims.put(claim, NOW.toString());

        assertInvalid(claims);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "iat",
        "exp",
        "nbf"
    })
    void debeRechazarFechasComoNumero(
        String claim
    ) {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            claim,
            NOW.getEpochSecond()
        );

        assertInvalid(claims);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "iat",
        "exp",
        "nbf"
    })
    void debeRechazarFechasComoBooleano(
        String claim
    ) {

        Map<String, Object> claims = claimsValidos();

        claims.put(claim, true);

        assertInvalid(claims);
    }

    @Test
    void debeRechazarNotBeforeNulo() {

        Map<String, Object> claims = claimsValidos();

        claims.put(JwtClaims.NOT_BEFORE, null);

        assertInvalid(claims);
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

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            value
        );

        assertInvalid(claims);
    }

    @ParameterizedTest
    @ValueSource(ints = {
        0,
        1,
        -1
    })
    void debeRechazarIndicadorPasswordComoNumero(
        int value
    ) {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            value
        );

        assertInvalid(claims);
    }

    @Test
    void debeAceptarIndicadorPasswordVerdadero() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            true
        );

        Map<String, Object> result =
            converter.convert(claims);

        assertEquals(
            Boolean.TRUE,
            result.get(
                JwtClaims.PASSWORD_CHANGE_REQUIRED
            )
        );
    }

    @Test
    void noDebeModificarMapaOriginal() {

        Map<String, Object> claims = claimsValidos();

        Map<String, Object> original =
            new HashMap<>(claims);

        converter.convert(claims);

        assertEquals(original, claims);
    }

    @Test
    void noDebeGenerarIatAutomaticamente() {

        Map<String, Object> claims = claimsValidos();

        claims.remove(JwtClaims.ISSUED_AT);

        assertInvalid(claims);
    }

    @Test
    void noDebeExponerValoresInvalidosEnExcepcion() {

        Map<String, Object> claims = claimsValidos();

        String confidentialValue =
            "confidential-test-value";

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            confidentialValue
        );

        BadJwtException exception = assertThrows(
            BadJwtException.class,
            () -> converter.convert(claims)
        );

        assertEquals(
            "Token de acceso invalido",
            exception.getMessage()
        );

        assertFalse(
            exception.getMessage()
                .contains(confidentialValue)
        );
    }

    private Map<String, Object> claimsValidos() {

        Map<String, Object> claims = new HashMap<>();

        claims.put(
            JwtClaims.SUBJECT,
            USER_ID
        );

        claims.put(
            JwtClaims.ISSUER,
            ISSUER
        );

        claims.put(
            JwtClaims.AUDIENCE,
            List.of(AUDIENCE)
        );

        claims.put(
            JwtClaims.ISSUED_AT,
            Date.from(NOW)
        );

        claims.put(
            JwtClaims.EXPIRES_AT,
            Date.from(NOW.plusSeconds(900))
        );

        claims.put(
            JwtClaims.JWT_ID,
            UUID.randomUUID().toString()
        );

        claims.put(
            JwtClaims.ROLES,
            List.of("ESTUDIANTE")
        );

        claims.put(
            JwtClaims.AUTH_ORIGIN,
            "LOCAL"
        );

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            false
        );

        return claims;
    }

    private void assertInvalid(
        Map<String, Object> claims
    ) {

        BadJwtException exception = assertThrows(
            BadJwtException.class,
            () -> converter.convert(claims)
        );

        assertEquals(
            "Token de acceso invalido",
            exception.getMessage()
        );
    }
}
