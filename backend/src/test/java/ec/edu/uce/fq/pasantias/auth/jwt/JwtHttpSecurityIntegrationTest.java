package ec.edu.uce.fq.pasantias.auth.jwt;

import ec.edu.uce.fq.pasantias.auth.model.AccessToken;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.auth.model.RefreshTokenResult;
import ec.edu.uce.fq.pasantias.config.AppProperties;
import ec.edu.uce.fq.pasantias.config.JwtConfig;
import ec.edu.uce.fq.pasantias.config.SecurityConfig;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import jakarta.servlet.http.Cookie;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringJUnitWebConfig(
    JwtHttpSecurityIntegrationTest.TestConfig.class
)
class JwtHttpSecurityIntegrationTest {

    private static final String ISSUER =
        "pasantias-fq-test";

    private static final String AUDIENCE =
        "pasantias-fq-api-test";

    private static final String PUBLIC_PATH =
        "/actuator/health/jwt-test";

    private static final String PROTECTED_PATH =
        "/api/test/protected";

    private static final String ADMIN_PATH =
        "/api/test/admin";

    private static final String STUDENT_PATH =
        "/api/test/student";

    private static final String IDENTITY_PATH =
        "/api/test/identity";

    private static final String POST_PATH =
        "/api/test/action";

    private static final Instant NOW =
        Instant.parse("2026-11-29T12:00:00Z");

    private static final UUID USER_ID =
        UUID.fromString(
            "550e8400-e29b-41d4-a716-446655440000"
        );

    private static final UUID SESSION_ID = UUID.fromString("550e8400-e29b-41d4-a716-446655440001");

    private static final String TEST_SECRET =
        generarSecreto();

    @Autowired
    private WebApplicationContext applicationContext;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JwtEncoder jwtEncoder;

    private MockMvc mockMvc;

    @DynamicPropertySource
    static void configurarPropiedades(
        DynamicPropertyRegistry registry
    ) {

        registry.add(
            "app.jwt.secret",
            () -> TEST_SECRET
        );

        registry.add(
            "app.jwt.expiracion-minutos",
            () -> 15
        );

        registry.add(
            "app.jwt.issuer",
            () -> ISSUER
        );

        registry.add(
            "app.jwt.audience",
            () -> AUDIENCE
        );

        registry.add(
            "app.storage.path",
            () -> "./data/test"
        );

        registry.add(
            "app.storage.max-archivo-mb",
            () -> 10
        );
    }

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
            .webAppContextSetup(applicationContext)
            .apply(springSecurity())
            .build();
    }

    @Test
    void debePermitirRecursoPublicoSinToken()
            throws Exception {

        mockMvc.perform(
            get(PUBLIC_PATH)
        )
        .andExpect(status().isOk())
        .andExpect(content().string("public"));
    }

    @Test
    void debeRechazarRecursoProtegidoSinToken()
            throws Exception {

        mockMvc.perform(
            get(PROTECTED_PATH)
        )
        .andExpect(status().isUnauthorized())
        .andExpect(
            header().exists(
                HttpHeaders.WWW_AUTHENTICATE
            )
        );
    }

    @ParameterizedTest
    @EnumSource(Rol.class)
    void debePermitirTokenValidoConCadaRol(
        Rol role
    ) throws Exception {

        AccessToken token = generarToken(
            Set.of(role),
            false
        );

        mockMvc.perform(
            get(PROTECTED_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    bearer(token)
                )
        )
        .andExpect(status().isOk())
        .andExpect(content().string("protected"));
    }

    @Test
    void debeIdentificarUsuarioMedianteUuid()
            throws Exception {

        AccessToken token = generarToken(
            Set.of(Rol.ESTUDIANTE),
            false
        );

        mockMvc.perform(
            get(IDENTITY_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    bearer(token)
                )
        )
        .andExpect(status().isOk())
        .andExpect(
            content().string(USER_ID.toString())
        );
    }

    @Test
    void debePermitirAccesoAdministrativoConRolAdmin()
            throws Exception {

        AccessToken token = generarToken(
            Set.of(Rol.ADMIN),
            false
        );

        mockMvc.perform(
            get(ADMIN_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    bearer(token)
                )
        )
        .andExpect(status().isOk())
        .andExpect(content().string("admin"));
    }

    @ParameterizedTest
    @EnumSource(
        value = Rol.class,
        names = {"ADMIN"},
        mode = EnumSource.Mode.EXCLUDE
    )
    void debeDenegarAccesoAdministrativoAOtrosRoles(
        Rol role
    ) throws Exception {

        AccessToken token = generarToken(
            Set.of(role),
            false
        );

        mockMvc.perform(
            get(ADMIN_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    bearer(token)
                )
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void debePermitirAccesoEstudianteConRolEstudiante()
            throws Exception {

        AccessToken token = generarToken(
            Set.of(Rol.ESTUDIANTE),
            false
        );

        mockMvc.perform(
            get(STUDENT_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    bearer(token)
                )
        )
        .andExpect(status().isOk())
        .andExpect(content().string("student"));
    }

    @Test
    void noDebeConcederRolEstudianteAutomaticamenteAlAdmin()
            throws Exception {

        AccessToken token = generarToken(
            Set.of(Rol.ADMIN),
            false
        );

        mockMvc.perform(
            get(STUDENT_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    bearer(token)
                )
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void debePermitirMultiplesRolesValidos()
            throws Exception {

        AccessToken token = generarToken(
            Set.of(
                Rol.ADMIN,
                Rol.ESTUDIANTE
            ),
            false
        );

        mockMvc.perform(
            get(ADMIN_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    bearer(token)
                )
        )
        .andExpect(status().isOk());

        mockMvc.perform(
            get(STUDENT_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    bearer(token)
                )
        )
        .andExpect(status().isOk());
    }

    @ParameterizedTest
    @EnumSource(Rol.class)
    void debeDenegarAccesoConCambioObligatorio(
        Rol role
    ) throws Exception {

        AccessToken token = generarToken(
            Set.of(role),
            true
        );

        mockMvc.perform(
            get(PROTECTED_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    bearer(token)
                )
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void debeDenegarAdminConCambioObligatorio()
            throws Exception {

        AccessToken token = generarToken(
            Set.of(Rol.ADMIN),
            true
        );

        mockMvc.perform(
            get(ADMIN_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    bearer(token)
                )
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void debeDenegarMultiplesRolesConCambioObligatorio()
            throws Exception {

        AccessToken token = generarToken(
            Set.of(
                Rol.ADMIN,
                Rol.ESTUDIANTE,
                Rol.SECRETARIO,
                Rol.SUBDECANO
            ),
            true
        );

        mockMvc.perform(
            get(PROTECTED_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    bearer(token)
                )
        )
        .andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "invalid-token",
        "header.payload.signature",
        "a.b.c.d"
    })
    void debeRechazarTokensMalformados(
        String token
    ) throws Exception {

        mockMvc.perform(
            get(PROTECTED_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + token
                )
        )
        .andExpect(status().isUnauthorized());
    }

    @Test
    void debeRechazarFirmaAlterada()
            throws Exception {

        AccessToken token = generarToken(
            Set.of(Rol.ESTUDIANTE),
            false
        );

        String[] segments =
            token.tokenValue().split("\\.");

        byte[] signature = Base64.getUrlDecoder()
            .decode(segments[2]);

        signature[0] ^= 1;

        segments[2] = Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(signature);

        String alteredToken =
            String.join(".", segments);

        mockMvc.perform(
            get(PROTECTED_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + alteredToken
                )
        )
        .andExpect(status().isUnauthorized());
    }

    @Test
    void debeRechazarTokenExpirado()
            throws Exception {

        String token = firmarToken(
            NOW.minusSeconds(901),
            NOW.minusSeconds(1),
            ISSUER,
            AUDIENCE,
            JwtClaims.TOKEN_TYPE
        );

        assertUnauthorized(token);
    }

    @Test
    void debeRechazarTokenEnExpiracionExacta()
            throws Exception {

        String token = firmarToken(
            NOW.minusSeconds(900),
            NOW,
            ISSUER,
            AUDIENCE,
            JwtClaims.TOKEN_TYPE
        );

        assertUnauthorized(token);
    }

    @Test
    void debeRechazarTokenConEmisorIncorrecto()
            throws Exception {

        String token = firmarToken(
            NOW,
            NOW.plusSeconds(900),
            "invalid-issuer",
            AUDIENCE,
            JwtClaims.TOKEN_TYPE
        );

        assertUnauthorized(token);
    }

    @Test
    void debeRechazarTokenConAudienciaIncorrecta()
            throws Exception {

        String token = firmarToken(
            NOW,
            NOW.plusSeconds(900),
            ISSUER,
            "invalid-audience",
            JwtClaims.TOKEN_TYPE
        );

        assertUnauthorized(token);
    }

    @Test
    void debeRechazarTipoDeTokenIncompatible()
            throws Exception {

        String token = firmarToken(
            NOW,
            NOW.plusSeconds(900),
            ISSUER,
            AUDIENCE,
            "refresh+jwt"
        );

        assertUnauthorized(token);
    }

    @Test
    void debeRechazarTokenEmitidoEnElFuturo()
            throws Exception {

        String token = firmarToken(
            NOW.plusSeconds(1),
            NOW.plusSeconds(901),
            ISSUER,
            AUDIENCE,
            JwtClaims.TOKEN_TYPE
        );

        assertUnauthorized(token);
    }

    @Test
    void noDebeAceptarTokenMedianteQueryParameter()
            throws Exception {

        AccessToken token = generarToken(
            Set.of(Rol.ADMIN),
            false
        );

        mockMvc.perform(
            get(PROTECTED_PATH)
                .param(
                    "access_token",
                    token.tokenValue()
                )
        )
        .andExpect(status().isUnauthorized());
    }

    @Test
    void noDebeAceptarTokenMedianteFormulario()
            throws Exception {

        AccessToken token = generarToken(
            Set.of(Rol.ADMIN),
            false
        );

        mockMvc.perform(
            post(POST_PATH)
                .contentType(
                    MediaType.APPLICATION_FORM_URLENCODED
                )
                .param(
                    "access_token",
                    token.tokenValue()
                )
        )
        .andExpect(status().isUnauthorized());
    }

    @Test
    void noDebeAceptarTokenMedianteCookie()
            throws Exception {

        AccessToken token = generarToken(
            Set.of(Rol.ADMIN),
            false
        );

        mockMvc.perform(
            get(PROTECTED_PATH)
                .cookie(
                    new Cookie(
                        "access_token",
                        token.tokenValue()
                    )
                )
        )
        .andExpect(status().isUnauthorized());
    }

    @Test
    void noDebeAceptarAutenticacionBasic()
            throws Exception {

        mockMvc.perform(
            get(PROTECTED_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Basic dGVzdDp0ZXN0"
                )
        )
        .andExpect(status().isUnauthorized());
    }

    @Test
    void debePermitirPostConBearerValido()
            throws Exception {

        AccessToken token = generarToken(
            Set.of(Rol.ESTUDIANTE),
            false
        );

        mockMvc.perform(
            post(POST_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    bearer(token)
                )
        )
        .andExpect(status().isOk())
        .andExpect(content().string("action"));
    }

    @Test
    void noDebeCrearSesionHttpEnSolicitudAutenticada()
            throws Exception {

        AccessToken token = generarToken(
            Set.of(Rol.ESTUDIANTE),
            false
        );

        var result = mockMvc.perform(
            get(PROTECTED_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    bearer(token)
                )
        )
        .andExpect(status().isOk())
        .andReturn();

        assertNull(
            result.getRequest().getSession(false)
        );

        assertNull(
            result.getResponse().getCookie("JSESSIONID")
        );
    }

    @Test
    void noDebeCrearSesionHttpEnSolicitudRechazada()
            throws Exception {

        var result = mockMvc.perform(
            get(PROTECTED_PATH)
        )
        .andExpect(status().isUnauthorized())
        .andReturn();

        assertNull(
            result.getRequest().getSession(false)
        );

        assertNull(
            result.getResponse().getCookie("JSESSIONID")
        );
    }

    @Test
    void debeExigirTokenEnCadaSolicitud()
            throws Exception {

        AccessToken token = generarToken(
            Set.of(Rol.ADMIN),
            false
        );

        mockMvc.perform(
            get(PROTECTED_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    bearer(token)
                )
        )
        .andExpect(status().isOk());

        mockMvc.perform(
            get(PROTECTED_PATH)
        )
        .andExpect(status().isUnauthorized());
    }

    @Test
    void noDebePermitirRutasAuthGenericamente()
            throws Exception {

        mockMvc.perform(
            post("/api/auth/login")
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void debeProtegerRutasNoDeclaradasComoPublicas()
            throws Exception {

        mockMvc.perform(
            get("/api/unknown")
        )
        .andExpect(status().isUnauthorized());
    }

    @Test
    void noDebeExponerTokenCompletoEnRespuestaDeError()
            throws Exception {

        String invalidToken =
            "confidential.invalid.signature";

        var result = mockMvc.perform(
            get(PROTECTED_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + invalidToken
                )
        )
        .andExpect(status().isUnauthorized())
        .andReturn();

        assertFalse(
            result.getResponse()
                .getContentAsString()
                .contains(invalidToken)
        );

        for (String headerName :
                result.getResponse().getHeaderNames()) {

            for (String value :
                    result.getResponse().getHeaders(
                        headerName
                    )) {

                assertFalse(
                    value.contains(invalidToken)
                );
            }
        }
    }

    @Test
    void noDebeExponerSecretoJwtEnRespuesta()
            throws Exception {

        var result = mockMvc.perform(
            get(PROTECTED_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer invalid-token"
                )
        )
        .andExpect(status().isUnauthorized())
        .andReturn();

        assertFalse(
            result.getResponse()
                .getContentAsString()
                .contains(TEST_SECRET)
        );

        for (String headerName :
                result.getResponse().getHeaderNames()) {

            for (String value :
                    result.getResponse().getHeaders(
                        headerName
                    )) {

                assertFalse(
                    value.contains(TEST_SECRET)
                );
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "invalid-token",
        "header.payload.signature",
        "a.b.c.d",
        "confidential.invalid.signature"
    })
    void debeSanitizarRespuestaDeTokenInvalido(
        String token
    ) throws Exception {

        mockMvc.perform(
            get(PROTECTED_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + token
                )
        )
        .andExpect(status().isUnauthorized())
        .andExpect(
            header().string(
                HttpHeaders.WWW_AUTHENTICATE,
                "Bearer error=\"invalid_token\""
            )
        )
        .andExpect(content().string(""));
    }

    @Test
    void debeResponderChallengeGenericoSinToken()
            throws Exception {

        mockMvc.perform(
            get(PROTECTED_PATH)
        )
        .andExpect(status().isUnauthorized())
        .andExpect(
            header().string(
                HttpHeaders.WWW_AUTHENTICATE,
                "Bearer"
            )
        )
        .andExpect(content().string(""));
    }

    @Test
    void debeSanitizarRespuestaDeTokenExpirado()
            throws Exception {

        String token = firmarToken(
            NOW.minusSeconds(901),
            NOW.minusSeconds(1),
            ISSUER,
            AUDIENCE,
            JwtClaims.TOKEN_TYPE
        );

        mockMvc.perform(
            get(PROTECTED_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + token
                )
        )
        .andExpect(status().isUnauthorized())
        .andExpect(
            header().string(
                HttpHeaders.WWW_AUTHENTICATE,
                "Bearer error=\"invalid_token\""
            )
        )
        .andExpect(content().string(""));
    }

    @Test
    void debeImpedirCacheDeRespuestaNoAutorizada()
            throws Exception {

        mockMvc.perform(
            get(PROTECTED_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer invalid-token"
                )
        )
        .andExpect(status().isUnauthorized())
        .andExpect(
            header().string(
                HttpHeaders.CACHE_CONTROL,
                "no-store"
            )
        )
        .andExpect(
            header().string(
                HttpHeaders.PRAGMA,
                "no-cache"
            )
        );
    }

    private void assertUnauthorized(String token)
            throws Exception {

        mockMvc.perform(
            get(PROTECTED_PATH)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + token
                )
        )
        .andExpect(status().isUnauthorized());
    }

    private AccessToken generarToken(
        Set<Rol> roles,
        boolean passwordChangeRequired
    ) {

        AuthResult result = new AuthResult(
            USER_ID,
            "estudiante@example.com",
            roles,
            AuthOrigen.LOCAL,
            passwordChangeRequired
        );

        return jwtService.generarAccessToken(result, sesionDePrueba());
    }

    private String bearer(AccessToken token) {

        return "Bearer " + token.tokenValue();
    }

    private String firmarToken(
        Instant issuedAt,
        Instant expiresAt,
        String issuer,
        String audience,
        String type
    ) {

        JwsHeader header =
            JwsHeader.with(MacAlgorithm.HS256)
                .type(type)
                .build();

        JwtClaimsSet claims =
            JwtClaimsSet.builder()
                .subject(USER_ID.toString())
                .issuer(issuer)
                .audience(List.of(audience))
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .id(UUID.randomUUID().toString())
                .claim(JwtClaims.SESSION_ID, SESSION_ID.toString())
                .claim(
                    JwtClaims.ROLES,
                    List.of("ESTUDIANTE")
                )
                .claim(
                    JwtClaims.AUTH_ORIGIN,
                    "LOCAL"
                )
                .claim(
                    JwtClaims.PASSWORD_CHANGE_REQUIRED,
                    false
                )
                .build();

        return jwtEncoder.encode(
            JwtEncoderParameters.from(
                header,
                claims
            )
        ).getTokenValue();
    }

    private static RefreshTokenResult sesionDePrueba() {
        return new RefreshTokenResult(USER_ID, SESSION_ID, "A".repeat(43),
            NOW, NOW.plusSeconds(28800));
    }

    private static String generarSecreto() {

        byte[] bytes = new byte[32];

        new SecureRandom().nextBytes(bytes);

        return Base64.getEncoder()
            .encodeToString(bytes);
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    @EnableConfigurationProperties(AppProperties.class)
    @Import({
        JwtConfig.class,
        SecurityConfig.class,
        JwtPropertiesValidator.class,
        JwtService.class,
        JwtAuthorityConverter.class,
        JwtPasswordChangeAuthorizationManager.class,
        JwtAuthenticationEntryPoint.class
    })
    static class TestConfig {

        @Bean
        SessionAccessValidator sessionAccessValidator() {
            SessionAccessValidator validator = org.mockito.Mockito.mock(SessionAccessValidator.class);
            org.mockito.Mockito.when(validator.validate(org.mockito.ArgumentMatchers.any(Jwt.class)))
                .thenAnswer(invocation -> {
                    Jwt jwt = invocation.getArgument(0);
                    return USER_ID.toString().equals(jwt.getSubject())
                        && SESSION_ID.toString().equals(jwt.getClaims().get(JwtClaims.SESSION_ID))
                        ? org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.success()
                        : org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.failure(
                            new org.springframework.security.oauth2.core.OAuth2Error("invalid_token"));
                });
            return validator;
        }

        @Bean
        Clock clock() {

            return Clock.fixed(
                NOW,
                ZoneOffset.UTC
            );
        }

        @Bean
        TestController testController() {

            return new TestController();
        }
    }

    @TestComponent
    @RestController
    static class TestController {

        @GetMapping(PUBLIC_PATH)
        public String publicResource() {

            return "public";
        }

        @GetMapping(PROTECTED_PATH)
        public String protectedResource() {

            return "protected";
        }

        @PreAuthorize("hasRole('ADMIN')")
        @GetMapping(ADMIN_PATH)
        public String adminResource() {

            return "admin";
        }

        @PreAuthorize("hasRole('ESTUDIANTE')")
        @GetMapping(STUDENT_PATH)
        public String studentResource() {

            return "student";
        }

        @GetMapping(IDENTITY_PATH)
        public String identityResource(
            Authentication authentication
        ) {

            return authentication.getName();
        }

        @PostMapping(POST_PATH)
        public String protectedAction() {

            return "action";
        }
    }
}
