
package ec.edu.uce.fq.pasantias.auth.jwt;

import ec.edu.uce.fq.pasantias.auth.model.AccessToken;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.config.AppProperties;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import org.mockito.ArgumentCaptor;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtEncodingException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtServiceTest {

    private static final String ISSUER =
        "pasantias-fq-test";

    private static final String AUDIENCE =
        "pasantias-fq-api-test";

    private static final String EMAIL =
        "estudiante@example.com";

    private static final String TOKEN_VALUE =
        "header.payload.signature";

    private static final UUID USER_ID =
        UUID.fromString(
            "550e8400-e29b-41d4-a716-446655440000"
        );

    private static final Instant NOW =
        Instant.parse("2026-11-29T12:00:00Z");

    private JwtEncoder jwtEncoder;

    private AppProperties appProperties;

    private Clock clock;

    private JwtService jwtService;

    @BeforeEach
    void setUp() {

        jwtEncoder = mock(JwtEncoder.class);

        clock = Clock.fixed(
            NOW,
            ZoneOffset.UTC
        );

        appProperties = new AppProperties(
            new AppProperties.Jwt(
                "unused-test-secret",
                15,
                ISSUER,
                AUDIENCE
            ),
            new AppProperties.Storage(
                "./data/test",
                10
            )
        );

        jwtService = new JwtService(
            jwtEncoder,
            appProperties,
            clock
        );
    }

    @Test
    void debeGenerarAccessToken() {

        configurarEncoder();

        AccessToken token =
            jwtService.generarAccessToken(
                crearAuthResult(
                    Set.of(Rol.ESTUDIANTE),
                    false
                )
            );

        assertNotNull(token);

        assertEquals(
            TOKEN_VALUE,
            token.tokenValue()
        );

        assertEquals(
            "Bearer",
            token.tokenType()
        );

        verify(jwtEncoder, times(1))
            .encode(any(JwtEncoderParameters.class));
    }

    @Test
    void debeUtilizarAlgoritmoHS256() {

        JwtEncoderParameters parameters =
            generarYCapturar(
                Set.of(Rol.ESTUDIANTE),
                false
            );

        assertEquals(
            MacAlgorithm.HS256,
            parameters.getJwsHeader().getAlgorithm()
        );
    }

    @Test
    void debeIncorporarTipoAccessToken() {

        JwtEncoderParameters parameters =
            generarYCapturar(
                Set.of(Rol.ESTUDIANTE),
                false
            );

        assertEquals(
            "at+jwt",
            parameters.getJwsHeader().getType()
        );
    }

    @Test
    void debeIncorporarUuidComoSubject() {

        JwtEncoderParameters parameters =
            generarYCapturar(
                Set.of(Rol.ESTUDIANTE),
                false
            );

        assertEquals(
            USER_ID.toString(),
            parameters.getClaims().getSubject()
        );
    }

    @Test
    void debeIncorporarIssuerConfigurado() {

        Map<String, Object> claims =
            obtenerClaims(
                Set.of(Rol.ESTUDIANTE),
                false
            );

        assertEquals(
            ISSUER,
            claims.get(JwtClaims.ISSUER)
        );
    }

    @Test
    void debeIncorporarAudienceConfigurada() {

        JwtEncoderParameters parameters =
            generarYCapturar(
                Set.of(Rol.ESTUDIANTE),
                false
            );

        assertEquals(
            List.of(AUDIENCE),
            parameters.getClaims().getAudience()
        );
    }

    @Test
    void debeUtilizarClockParaFechaEmision() {

        JwtEncoderParameters parameters =
            generarYCapturar(
                Set.of(Rol.ESTUDIANTE),
                false
            );

        assertEquals(
            NOW,
            parameters.getClaims().getIssuedAt()
        );
    }

    @Test
    void debeCalcularExpiracionDe15Minutos() {

        JwtEncoderParameters parameters =
            generarYCapturar(
                Set.of(Rol.ESTUDIANTE),
                false
            );

        assertEquals(
            NOW.plusSeconds(900),
            parameters.getClaims().getExpiresAt()
        );
    }

    @Test
    void debeConservarFechasEnAccessToken() {

        configurarEncoder();

        AccessToken token =
            jwtService.generarAccessToken(
                crearAuthResult(
                    Set.of(Rol.ESTUDIANTE),
                    false
                )
            );

        assertAll(
            () -> assertEquals(
                NOW,
                token.issuedAt()
            ),
            () -> assertEquals(
                NOW.plusSeconds(900),
                token.expiresAt()
            ),
            () -> assertEquals(
                Duration.ofMinutes(15),
                Duration.between(
                    token.issuedAt(),
                    token.expiresAt()
                )
            )
        );
    }

    @Test
    void debeTruncarEmisionASegundos() {

        Clock clockWithNanos = Clock.fixed(
            NOW.plusNanos(987654321),
            ZoneOffset.UTC
        );

        JwtService service = new JwtService(
            jwtEncoder,
            appProperties,
            clockWithNanos
        );

        configurarEncoder();

        AccessToken token =
            service.generarAccessToken(
                crearAuthResult(
                    Set.of(Rol.ESTUDIANTE),
                    false
                )
            );

        assertEquals(
            NOW,
            token.issuedAt()
        );

        assertEquals(
            NOW.plusSeconds(900),
            token.expiresAt()
        );
    }

    @Test
    void debeGenerarJtiValido() {

        JwtEncoderParameters parameters =
            generarYCapturar(
                Set.of(Rol.ESTUDIANTE),
                false
            );

        String identifier =
            parameters.getClaims().getId();

        assertNotNull(identifier);

        assertDoesNotThrow(
            () -> UUID.fromString(identifier)
        );
    }

    @Test
    void debeGenerarJtiDiferenteParaCadaToken() {

        configurarEncoder();

        AuthResult result = crearAuthResult(
            Set.of(Rol.ESTUDIANTE),
            false
        );

        jwtService.generarAccessToken(result);

        jwtService.generarAccessToken(result);

        ArgumentCaptor<JwtEncoderParameters> captor =
            ArgumentCaptor.forClass(
                JwtEncoderParameters.class
            );

        verify(jwtEncoder, times(2))
            .encode(captor.capture());

        List<JwtEncoderParameters> parameters =
            captor.getAllValues();

        String firstIdentifier =
            parameters.get(0).getClaims().getId();

        String secondIdentifier =
            parameters.get(1).getClaims().getId();

        assertNotEquals(
            firstIdentifier,
            secondIdentifier
        );
    }

    @ParameterizedTest
    @EnumSource(Rol.class)
    void debeConservarCadaRolPermitido(Rol role) {

        Map<String, Object> claims =
            obtenerClaims(
                Set.of(role),
                false
            );

        assertEquals(
            List.of(role.name()),
            claims.get(JwtClaims.ROLES)
        );
    }

    @Test
    void debeConservarMultiplesRoles() {

        Map<String, Object> claims =
            obtenerClaims(
                Set.of(
                    Rol.ESTUDIANTE,
                    Rol.SECRETARIO,
                    Rol.SUBDECANO,
                    Rol.ADMIN
                ),
                false
            );

        assertEquals(
            List.of(
                "ADMIN",
                "ESTUDIANTE",
                "SECRETARIO",
                "SUBDECANO"
            ),
            claims.get(JwtClaims.ROLES)
        );
    }

    @Test
    void debeOrdenarRolesDeterministicamente() {

        Map<String, Object> claims =
            obtenerClaims(
                Set.of(
                    Rol.SUBDECANO,
                    Rol.ADMIN,
                    Rol.ESTUDIANTE
                ),
                false
            );

        assertEquals(
            List.of(
                "ADMIN",
                "ESTUDIANTE",
                "SUBDECANO"
            ),
            claims.get(JwtClaims.ROLES)
        );
    }

    @Test
    void debeConservarOrigenLocal() {

        Map<String, Object> claims =
            obtenerClaims(
                Set.of(Rol.ESTUDIANTE),
                false
            );

        assertEquals(
            "LOCAL",
            claims.get(JwtClaims.AUTH_ORIGIN)
        );
    }

    @Test
    void debeConservarCambioObligatorioDePassword() {

        Map<String, Object> claims =
            obtenerClaims(
                Set.of(Rol.ADMIN),
                true
            );

        assertEquals(
            Boolean.TRUE,
            claims.get(
                JwtClaims.PASSWORD_CHANGE_REQUIRED
            )
        );
    }

    @Test
    void debeConservarPasswordSinCambioObligatorio() {

        Map<String, Object> claims =
            obtenerClaims(
                Set.of(Rol.ESTUDIANTE),
                false
            );

        assertEquals(
            Boolean.FALSE,
            claims.get(
                JwtClaims.PASSWORD_CHANGE_REQUIRED
            )
        );
    }

    @Test
    void debeIncorporarExclusivamenteClaimsAutorizados() {

        Map<String, Object> claims =
            obtenerClaims(
                Set.of(Rol.ESTUDIANTE),
                false
            );

        assertEquals(
            Set.of(
                JwtClaims.SUBJECT,
                JwtClaims.ISSUER,
                JwtClaims.AUDIENCE,
                JwtClaims.ISSUED_AT,
                JwtClaims.EXPIRES_AT,
                JwtClaims.JWT_ID,
                JwtClaims.ROLES,
                JwtClaims.AUTH_ORIGIN,
                JwtClaims.PASSWORD_CHANGE_REQUIRED
            ),
            claims.keySet()
        );
    }

    @Test
    void noDebeIncorporarCorreoElectronico() {

        Map<String, Object> claims =
            obtenerClaims(
                Set.of(Rol.ESTUDIANTE),
                false
            );

        assertFalse(
            claims.containsKey("email")
        );

        assertFalse(
            claims.containsKey("correo")
        );

        assertFalse(
            claims.containsValue(EMAIL)
        );
    }

    @Test
    void noDebeIncorporarCredencialesSensibles() {

        Map<String, Object> claims =
            obtenerClaims(
                Set.of(Rol.ADMIN),
                false
            );

        assertAll(
            () -> assertFalse(
                claims.containsKey("password")
            ),
            () -> assertFalse(
                claims.containsKey("password_hash")
            ),
            () -> assertFalse(
                claims.containsKey("passwordHash")
            ),
            () -> assertFalse(
                claims.containsKey("secret")
            ),
            () -> assertFalse(
                claims.containsKey("refresh_token")
            ),
            () -> assertFalse(
                claims.containsKey("cedula")
            )
        );
    }

    @Test
    void debeRechazarAuthResultNulo() {

        assertThrows(
            NullPointerException.class,
            () -> jwtService.generarAccessToken(null)
        );

        verifyNoInteractions(jwtEncoder);
    }

    @Test
    void debeRechazarUsuariosSinRoles() {

        AuthResult result = crearAuthResult(
            Set.of(),
            false
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> jwtService.generarAccessToken(result)
        );

        verifyNoInteractions(jwtEncoder);
    }

    @Test
    void debePropagarErroresDelEncoder() {

        JwtEncodingException exception =
            new JwtEncodingException(
                "Error de firma simulado"
            );

        when(jwtEncoder.encode(
            any(JwtEncoderParameters.class)
        )).thenThrow(exception);

        AuthResult result = crearAuthResult(
            Set.of(Rol.ESTUDIANTE),
            false
        );

        JwtEncodingException actual =
            assertThrows(
                JwtEncodingException.class,
                () -> jwtService.generarAccessToken(
                    result
                )
            );

        assertSame(
            exception,
            actual
        );
    }

    @Test
    void debeRechazarEncoderNulo() {

        assertThrows(
            NullPointerException.class,
            () -> new JwtService(
                null,
                appProperties,
                clock
            )
        );
    }

    @Test
    void debeRechazarAppPropertiesNulas() {

        assertThrows(
            NullPointerException.class,
            () -> new JwtService(
                jwtEncoder,
                null,
                clock
            )
        );
    }

    @Test
    void debeRechazarJwtPropertiesNulas() {

        AppProperties invalidProperties =
            new AppProperties(
                null,
                new AppProperties.Storage(
                    "./data/test",
                    10
                )
            );

        assertThrows(
            NullPointerException.class,
            () -> new JwtService(
                jwtEncoder,
                invalidProperties,
                clock
            )
        );
    }

    @Test
    void debeRechazarClockNulo() {

        assertThrows(
            NullPointerException.class,
            () -> new JwtService(
                jwtEncoder,
                appProperties,
                null
            )
        );
    }

    @Test
    void noDebeExponerTokenEnToString() {

        configurarEncoder();

        AccessToken token =
            jwtService.generarAccessToken(
                crearAuthResult(
                    Set.of(Rol.ADMIN),
                    false
                )
            );

        assertEquals(
            "AccessToken[REDACTED]",
            token.toString()
        );

        assertFalse(
            token.toString().contains(TOKEN_VALUE)
        );
    }

    private AuthResult crearAuthResult(
        Set<Rol> roles,
        boolean passwordChangeRequired
    ) {

        return new AuthResult(
            USER_ID,
            EMAIL,
            roles,
            AuthOrigen.LOCAL,
            passwordChangeRequired
        );
    }

    private void configurarEncoder() {

        Jwt encodedJwt = mock(Jwt.class);

        when(encodedJwt.getTokenValue())
            .thenReturn(TOKEN_VALUE);

        when(jwtEncoder.encode(
            any(JwtEncoderParameters.class)
        )).thenReturn(encodedJwt);
    }

    private JwtEncoderParameters generarYCapturar(
        Set<Rol> roles,
        boolean passwordChangeRequired
    ) {

        configurarEncoder();

        jwtService.generarAccessToken(
            crearAuthResult(
                roles,
                passwordChangeRequired
            )
        );

        ArgumentCaptor<JwtEncoderParameters> captor =
            ArgumentCaptor.forClass(
                JwtEncoderParameters.class
            );

        verify(jwtEncoder)
            .encode(captor.capture());

        return captor.getValue();
    }

    private Map<String, Object> obtenerClaims(
        Set<Rol> roles,
        boolean passwordChangeRequired
    ) {

        return generarYCapturar(
            roles,
            passwordChangeRequired
        ).getClaims().getClaims();
    }
}
