package ec.edu.uce.fq.pasantias.auth.jwt;

import ec.edu.uce.fq.pasantias.auth.model.AccessToken;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.config.AppProperties;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtCryptographicIntegrationTest {

    private static final String ISSUER =
        "pasantias-fq-test";

    private static final String AUDIENCE =
        "pasantias-fq-api-test";

    private static final UUID USER_ID =
        UUID.fromString(
            "550e8400-e29b-41d4-a716-446655440000"
        );

    private static final Instant NOW =
        Instant.parse("2026-11-29T12:00:00Z");

    private SecretKey secretKey;

    private AppProperties properties;

    private JwtEncoder encoder;

    private JwtDecoder decoder;

    private JwtService jwtService;

    @BeforeEach
    void setUp() {

        secretKey = generarClave(32);

        properties = new AppProperties(
            new AppProperties.Jwt(
                Base64.getEncoder()
                    .encodeToString(secretKey.getEncoded()),
                15,
                ISSUER,
                AUDIENCE
            ),
            new AppProperties.Storage(
                "./data/test",
                10
            )
        );

        Clock clock = Clock.fixed(
            NOW,
            ZoneOffset.UTC
        );

        encoder = NimbusJwtEncoder
            .withSecretKey(secretKey)
            .algorithm(MacAlgorithm.HS256)
            .build();

        decoder = crearDecoder(
            secretKey,
            NOW
        );

        jwtService = new JwtService(
            encoder,
            properties,
            clock
        );
    }

    @Test
    void debeGenerarYValidarTokenReal() {

        AccessToken accessToken = generarToken();

        Jwt jwt = decoder.decode(
            accessToken.tokenValue()
        );

        assertAll(
            () -> assertEquals(
                USER_ID.toString(),
                jwt.getSubject()
            ),
            () -> assertEquals(
                ISSUER,
                jwt.getClaims().get(JwtClaims.ISSUER)
            ),
            () -> assertEquals(
                List.of(AUDIENCE),
                jwt.getAudience()
            ),
            () -> assertEquals(
                NOW,
                jwt.getIssuedAt()
            ),
            () -> assertEquals(
                NOW.plusSeconds(900),
                jwt.getExpiresAt()
            ),
            () -> assertEquals(
                "HS256",
                jwt.getHeaders().get("alg")
            ),
            () -> assertEquals(
                "at+jwt",
                jwt.getHeaders().get("typ")
            )
        );
    }

    @Test
    void debeConservarRolesEnTokenReal() {

        AccessToken accessToken =
            jwtService.generarAccessToken(
                crearAuthResult(
                    Set.of(
                        Rol.ADMIN,
                        Rol.SECRETARIO
                    ),
                    false
                )
            );

        Jwt jwt = decoder.decode(
            accessToken.tokenValue()
        );

        assertEquals(
            List.of("ADMIN", "SECRETARIO"),
            jwt.getClaims().get(JwtClaims.ROLES)
        );
    }

    @Test
    void debeConservarOrigenLocal() {

        Jwt jwt = decoder.decode(
            generarToken().tokenValue()
        );

        assertEquals(
            "LOCAL",
            jwt.getClaims().get(
                JwtClaims.AUTH_ORIGIN
            )
        );
    }

    @Test
    void debeConservarCambioObligatorioDePassword() {

        AccessToken token =
            jwtService.generarAccessToken(
                crearAuthResult(
                    Set.of(Rol.ESTUDIANTE),
                    true
                )
            );

        Jwt jwt = decoder.decode(
            token.tokenValue()
        );

        assertEquals(
            Boolean.TRUE,
            jwt.getClaims().get(
                JwtClaims.PASSWORD_CHANGE_REQUIRED
            )
        );
    }

    @Test
    void debeGenerarTokensDiferentes() {

        AccessToken first = generarToken();

        AccessToken second = generarToken();

        assertNotEquals(
            first.tokenValue(),
            second.tokenValue()
        );

        Jwt firstJwt = decoder.decode(
            first.tokenValue()
        );

        Jwt secondJwt = decoder.decode(
            second.tokenValue()
        );

        assertNotEquals(
            firstJwt.getId(),
            secondJwt.getId()
        );
    }

    @Test
    void debeGenerarIdentificadorJwtValido() {

        Jwt jwt = decoder.decode(
            generarToken().tokenValue()
        );

        assertDoesNotThrow(
            () -> UUID.fromString(jwt.getId())
        );
    }

    @Test
    void debeGenerarTresSegmentosJwt() {

        String[] segments = generarToken()
            .tokenValue()
            .split("\\.", -1);

        assertEquals(
            3,
            segments.length
        );

        for (String segment : segments) {

            assertFalse(segment.isBlank());
        }
    }

    @Test
    void debeRechazarTokenFirmadoConOtraClave() {

        JwtDecoder anotherDecoder =
            crearDecoder(
                generarClave(32),
                NOW
            );

        assertThrows(
            JwtException.class,
            () -> anotherDecoder.decode(
                generarToken().tokenValue()
            )
        );
    }

    @Test
    void debeRechazarFirmaAlterada() {

        String[] segments = generarToken()
            .tokenValue()
            .split("\\.");

        byte[] signature = Base64.getUrlDecoder()
            .decode(segments[2]);

        signature[0] ^= 1;

        segments[2] = Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(signature);

        assertInvalid(
            String.join(".", segments)
        );
    }

    @Test
    void debeRechazarPayloadAlterado() {

        String[] segments = generarToken()
            .tokenValue()
            .split("\\.");

        String payload = new String(
            Base64.getUrlDecoder()
                .decode(segments[1]),
            StandardCharsets.UTF_8
        );

        assertTrue(
            payload.contains("ESTUDIANTE")
        );

        String alteredPayload = payload.replace(
            "ESTUDIANTE",
            "ADMIN"
        );

        segments[1] = Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(
                alteredPayload.getBytes(
                    StandardCharsets.UTF_8
                )
            );

        assertInvalid(
            String.join(".", segments)
        );
    }

    @Test
    void debeRechazarEncabezadoAlterado() {

        String[] segments = generarToken()
            .tokenValue()
            .split("\\.");

        String header =
            "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";

        segments[0] = Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(
                header.getBytes(
                    StandardCharsets.UTF_8
                )
            );

        assertInvalid(
            String.join(".", segments)
        );
    }

    @Test
    void debeRechazarTokenSinFirma() {

        String[] segments = generarToken()
            .tokenValue()
            .split("\\.");

        String unsignedToken =
            segments[0] + "." + segments[1] + ".";

        assertInvalid(unsignedToken);
    }

    @Test
    void debeRechazarAlgoritmoNone() {

        String[] segments = generarToken()
            .tokenValue()
            .split("\\.");

        String header =
            "{\"alg\":\"none\",\"typ\":\"at+jwt\"}";

        String unsignedHeader =
            Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(
                    header.getBytes(
                        StandardCharsets.UTF_8
                    )
                );

        String unsignedToken =
            unsignedHeader + "." + segments[1] + ".";

        assertInvalid(unsignedToken);
    }

    @Test
    void debeRechazarTokenFirmadoConHS512() {

        byte[] keyBytes = new byte[64];

        new SecureRandom().nextBytes(keyBytes);

        SecretKey hs512Key =
            new SecretKeySpec(
                keyBytes,
                "HmacSHA512"
            );

        SecretKey hs256Key =
            new SecretKeySpec(
                keyBytes,
                "HmacSHA256"
            );

        JwtEncoder hs512Encoder =
            NimbusJwtEncoder
                .withSecretKey(hs512Key)
                .algorithm(MacAlgorithm.HS512)
                .build();

        String token = hs512Encoder.encode(
            JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS512)
                    .type("at+jwt")
                    .build(),
                construirClaims(claimsValidos())
            )
        ).getTokenValue();

        JwtDecoder hs256Decoder =
            crearDecoder(hs256Key, NOW);

        assertThrows(
            JwtException.class,
            () -> hs256Decoder.decode(token)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "invalid-token",
        "header.payload",
        "header.payload.signature",
        "a.b.c.d",
        "%%%.%%%.%%%"
    })
    void debeRechazarTokensMalformados(
        String token
    ) {

        assertThrows(
            JwtException.class,
            () -> decoder.decode(token)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        " "
    })
    void debeRechazarTokensVacios(
        String token
    ) {

        assertThrows(
            RuntimeException.class,
            () -> decoder.decode(token)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "JWT",
        "refresh+jwt",
        "Bearer",
        "AT+JWT"
    })
    void debeRechazarTiposIncompatiblesAunqueFirmaSeaValida(
        String type
    ) {

        String token = firmar(
            claimsValidos(),
            type
        );

        assertInvalid(token);
    }

    @Test
    void debeRechazarEmisorIncorrectoConFirmaValida() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.ISSUER,
            "otro-emisor"
        );

        assertInvalid(firmar(claims));
    }

    @Test
    void debeRechazarAudienciaIncorrectaConFirmaValida() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.AUDIENCE,
            List.of("otra-api")
        );

        assertInvalid(firmar(claims));
    }

    @Test
    void debeRechazarMultiplesAudiencias() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.AUDIENCE,
            List.of(AUDIENCE, "otra-api")
        );

        assertInvalid(firmar(claims));
    }

    @Test
    void debeRechazarSubjectInvalido() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.SUBJECT,
            "invalid-uuid"
        );

        assertInvalid(firmar(claims));
    }

    @Test
    void debeRechazarJtiInvalido() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.JWT_ID,
            "invalid-token-id"
        );

        assertInvalid(firmar(claims));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "sub",
        "iss",
        "aud",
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

        assertInvalid(firmar(claims));
    }

    @Test
    void debeRechazarRolesDesconocidos() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.ROLES,
            List.of("SUPERADMIN")
        );

        assertInvalid(firmar(claims));
    }

    @Test
    void debeRechazarRolesDuplicados() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.ROLES,
            List.of("ADMIN", "ADMIN")
        );

        assertInvalid(firmar(claims));
    }

    @Test
    void debeRechazarRolesVacios() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.ROLES,
            List.of()
        );

        assertInvalid(firmar(claims));
    }

    @Test
    void debeRechazarRolesComoString() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.ROLES,
            "ADMIN"
        );

        assertInvalid(firmar(claims));
    }

    @Test
    void debeRechazarOrigenIncompatible() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.AUTH_ORIGIN,
            "OIDC"
        );

        assertInvalid(firmar(claims));
    }

    @Test
    void debeRechazarIndicadorPasswordNoBooleano() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.PASSWORD_CHANGE_REQUIRED,
            "false"
        );

        assertInvalid(firmar(claims));
    }

    @Test
    void debeAceptarTokenUnSegundoAntesDeExpirar() {

        AccessToken token = generarToken();

        JwtDecoder futureDecoder =
            crearDecoder(
                secretKey,
                NOW.plusSeconds(899)
            );

        assertDoesNotThrow(
            () -> futureDecoder.decode(
                token.tokenValue()
            )
        );
    }

    @Test
    void debeRechazarTokenEnExpiracionExacta() {

        AccessToken token = generarToken();

        JwtDecoder futureDecoder =
            crearDecoder(
                secretKey,
                NOW.plusSeconds(900)
            );

        assertThrows(
            JwtException.class,
            () -> futureDecoder.decode(
                token.tokenValue()
            )
        );
    }

    @Test
    void debeRechazarTokenDespuesDeExpirar() {

        AccessToken token = generarToken();

        JwtDecoder futureDecoder =
            crearDecoder(
                secretKey,
                NOW.plusSeconds(901)
            );

        assertThrows(
            JwtException.class,
            () -> futureDecoder.decode(
                token.tokenValue()
            )
        );
    }

    @Test
    void debeRechazarTokenEmitidoEnElFuturo() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.ISSUED_AT,
            NOW.plusSeconds(1)
        );

        claims.put(
            JwtClaims.EXPIRES_AT,
            NOW.plusSeconds(901)
        );

        assertInvalid(firmar(claims));
    }

    @Test
    void debeRechazarVigenciaSuperiorA15Minutos() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.EXPIRES_AT,
            NOW.plusSeconds(901)
        );

        assertInvalid(firmar(claims));
    }

    @Test
    void debeRechazarNotBeforeFuturo() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.NOT_BEFORE,
            NOW.plusSeconds(30)
        );

        assertInvalid(firmar(claims));
    }

    @Test
    void debeAceptarNotBeforeActual() {

        Map<String, Object> claims = claimsValidos();

        claims.put(
            JwtClaims.NOT_BEFORE,
            NOW
        );

        assertDoesNotThrow(
            () -> decoder.decode(
                firmar(claims)
            )
        );
    }

    @Test
    void noDebeIncluirDatosSensiblesEnTokenReal() {

        Jwt jwt = decoder.decode(
            generarToken().tokenValue()
        );

        Map<String, Object> claims = jwt.getClaims();

        assertAll(
            () -> assertFalse(
                claims.containsKey("password")
            ),
            () -> assertFalse(
                claims.containsKey("password_hash")
            ),
            () -> assertFalse(
                claims.containsKey("secret")
            ),
            () -> assertFalse(
                claims.containsKey("refresh_token")
            ),
            () -> assertFalse(
                claims.containsKey("email")
            ),
            () -> assertFalse(
                claims.containsKey("correo")
            ),
            () -> assertFalse(
                claims.containsKey("cedula")
            )
        );
    }

    @Test
    void debePermitirConversionDeAutoridadesDeTokenReal() {

        Jwt jwt = decoder.decode(
            generarToken().tokenValue()
        );

        JwtAuthorityConverter converter =
            new JwtAuthorityConverter();

        var authorities = converter.convert(jwt);

        assertEquals(
            List.of("ROLE_ESTUDIANTE"),
            authorities.stream()
                .map(authority ->
                    authority.getAuthority()
                )
                .toList()
        );
    }

    @Test
    void debeEliminarAutoridadesDeTokenConCambioObligatorio() {

        AccessToken token =
            jwtService.generarAccessToken(
                crearAuthResult(
                    Set.of(Rol.ADMIN),
                    true
                )
            );

        Jwt jwt = decoder.decode(
            token.tokenValue()
        );

        JwtAuthorityConverter converter =
            new JwtAuthorityConverter();

        assertTrue(
            converter.convert(jwt).isEmpty()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"iat", "exp"})
    void debeRechazarFechasObligatoriasAusentes(String claim) {
        Map<String, Object> claims = claimsValidos();
        claims.remove(claim);
        assertInvalid(firmar(claims));
    }

    @Test
    void debeRechazarTokenSinFechasObligatorias() {
        Map<String, Object> claims = claimsValidos();
        claims.remove(JwtClaims.ISSUED_AT);
        claims.remove(JwtClaims.EXPIRES_AT);
        assertInvalid(firmar(claims));
    }

    @Test
    void noDebeReconstruirIatDesdeExp() {
        Map<String, Object> claims = claimsValidos();
        claims.remove(JwtClaims.ISSUED_AT);
        String token = firmar(claims);
        assertThrows(JwtException.class, () -> decoder.decode(token));
    }

    @Test
    void debeAceptarTokenConTodasLasFechasValidas() {
        Map<String, Object> claims = claimsValidos();
        claims.put(JwtClaims.NOT_BEFORE, NOW);
        Jwt jwt = decoder.decode(firmar(claims));
        assertAll(
            () -> assertEquals(NOW, jwt.getIssuedAt()),
            () -> assertEquals(NOW.plusSeconds(900), jwt.getExpiresAt()),
            () -> assertEquals(NOW, jwt.getNotBefore())
        );
    }

    private SecretKey generarClave(int bytes) {

        byte[] key = new byte[bytes];

        new SecureRandom().nextBytes(key);

        return new SecretKeySpec(
            key,
            "HmacSHA256"
        );
    }

    private JwtDecoder crearDecoder(
        SecretKey key,
        Instant validationTime
    ) {

        NimbusJwtDecoder jwtDecoder =
            NimbusJwtDecoder
                .withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256)
                .validateType(false)
                .build();

        jwtDecoder.setClaimSetConverter(
            new JwtStrictClaimsConverter()
        );

        jwtDecoder.setJwtValidator(
            new JwtClaimsValidator(
                properties.jwt(),
                Clock.fixed(
                    validationTime,
                    ZoneOffset.UTC
                )
            )
        );

        return jwtDecoder;
    }

    private AuthResult crearAuthResult(
        Set<Rol> roles,
        boolean passwordChangeRequired
    ) {

        return new AuthResult(
            USER_ID,
            "estudiante@example.com",
            roles,
            AuthOrigen.LOCAL,
            passwordChangeRequired
        );
    }

    private AccessToken generarToken() {

        return jwtService.generarAccessToken(
            crearAuthResult(
                Set.of(Rol.ESTUDIANTE),
                false
            )
        );
    }

    private Map<String, Object> claimsValidos() {

        Map<String, Object> claims = new HashMap<>();

        claims.put(
            JwtClaims.SUBJECT,
            USER_ID.toString()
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
            NOW
        );

        claims.put(
            JwtClaims.EXPIRES_AT,
            NOW.plusSeconds(900)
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

    private JwtClaimsSet construirClaims(
        Map<String, Object> claims
    ) {

        return JwtClaimsSet.builder()
            .claims(values -> values.putAll(claims))
            .build();
    }

    private String firmar(
        Map<String, Object> claims
    ) {

        return firmar(
            claims,
            JwtClaims.TOKEN_TYPE
        );
    }

    private String firmar(
        Map<String, Object> claims,
        String type
    ) {

        JwsHeader header =
            JwsHeader.with(MacAlgorithm.HS256)
                .type(type)
                .build();

        return encoder.encode(
            JwtEncoderParameters.from(
                header,
                construirClaims(claims)
            )
        ).getTokenValue();
    }

    private void assertInvalid(String token) {

        assertThrows(
            JwtException.class,
            () -> decoder.decode(token)
        );
    }
}
