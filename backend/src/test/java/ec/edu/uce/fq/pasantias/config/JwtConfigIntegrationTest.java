package ec.edu.uce.fq.pasantias.config;

import ec.edu.uce.fq.pasantias.auth.exception.JwtConfigurationException;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtClaims;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtClaimsValidator;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtPropertiesValidator;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtService;
import ec.edu.uce.fq.pasantias.auth.jwt.SessionAccessValidator;
import ec.edu.uce.fq.pasantias.auth.model.AccessToken;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.auth.model.RefreshTokenResult;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;

import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;

import javax.crypto.SecretKey;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class JwtConfigIntegrationTest {

    private static final String ISSUER =
        "pasantias-fq-test";

    private static final String AUDIENCE =
        "pasantias-fq-api-test";

    private static final UUID SESSION_ID = UUID.fromString("550e8400-e29b-41d4-a716-446655440001");

    private static final String TEST_SECRET =
        generarSecreto(32);

    private static final Instant NOW =
        Instant.parse("2026-11-29T12:00:00Z");

    private static final UUID USER_ID =
        UUID.fromString(
            "550e8400-e29b-41d4-a716-446655440000"
        );

    private final ApplicationContextRunner contextRunner =
        new ApplicationContextRunner()
            .withUserConfiguration(
                TestConfiguration.class
            )
            .withPropertyValues(
                "app.jwt.expiracion-minutos=15",
                "app.jwt.issuer=" + ISSUER,
                "app.jwt.audience=" + AUDIENCE,
                "app.storage.path=./data/test",
                "app.storage.max-archivo-mb=10"
            );

    @Test
    void debeIniciarContextoConConfiguracionValida() {

        contextoValido().run(context -> {

            assertThat(context).hasNotFailed();

            assertThat(context)
                .hasSingleBean(AppProperties.class);

            assertThat(context)
                .hasSingleBean(JwtPropertiesValidator.class);

            assertThat(context)
                .hasSingleBean(JwtEncoder.class);

            assertThat(context)
                .hasSingleBean(JwtDecoder.class);

            assertThat(context)
                .hasSingleBean(JwtClaimsValidator.class);

            assertThat(context)
                .hasSingleBean(JwtService.class);

            assertThat(context)
                .hasSingleBean(SecretKey.class);
        });
    }

    @Test
    void debeRegistrarBeansConNombresEsperados() {

        contextoValido().run(context -> {

            assertThat(context).hasNotFailed();

            assertThat(context)
                .hasBean("jwtSecretKey");

            assertThat(context)
                .hasBean("jwtEncoder");

            assertThat(context)
                .hasBean("jwtDecoder");

            assertThat(context)
                .hasBean("jwtClaimsValidator");
        });
    }

    @Test
    void debeVincularPropiedadesExternas() {

        contextoValido().run(context -> {

            assertThat(context).hasNotFailed();

            AppProperties properties =
                context.getBean(AppProperties.class);

            assertAll(
                () -> assertEquals(
                    TEST_SECRET,
                    properties.jwt().secret()
                ),
                () -> assertEquals(
                    15,
                    properties.jwt().expiracionMinutos()
                ),
                () -> assertEquals(
                    ISSUER,
                    properties.jwt().issuer()
                ),
                () -> assertEquals(
                    AUDIENCE,
                    properties.jwt().audience()
                ),
                () -> assertEquals(
                    "./data/test",
                    properties.storage().path()
                ),
                () -> assertEquals(
                    10,
                    properties.storage().maxArchivoMb()
                )
            );
        });
    }

    @Test
    void debeConstruirClaveCriptograficaValida() {

        contextoValido().run(context -> {

            assertThat(context).hasNotFailed();

            SecretKey key = context.getBean(
                "jwtSecretKey",
                SecretKey.class
            );

            assertEquals(
                "HmacSHA256",
                key.getAlgorithm()
            );

            assertEquals(
                32,
                key.getEncoded().length
            );

            assertArrayEquals(
                Base64.getDecoder()
                    .decode(TEST_SECRET),
                key.getEncoded()
            );
        });
    }

    @ParameterizedTest
    @ValueSource(ints = {
        32,
        48,
        64
    })
    void debeIniciarConLongitudesDeClavePermitidas(
        int length
    ) {

        contextRunner
            .withPropertyValues(
                "app.jwt.secret="
                    + generarSecreto(length)
            )
            .run(context -> {

                assertThat(context).hasNotFailed();

                SecretKey key = context.getBean(
                    SecretKey.class
                );

                assertEquals(
                    length,
                    key.getEncoded().length
                );
            });
    }

    @Test
    void debeGenerarYValidarTokenConBeansReales() {

        contextoValido().run(context -> {

            assertThat(context).hasNotFailed();

            JwtService service =
                context.getBean(JwtService.class);

            JwtDecoder decoder =
                context.getBean(JwtDecoder.class);

            AccessToken token =
                service.generarAccessToken(
                    crearAuthResult(false), sesionDePrueba()
                );

            Jwt jwt = decoder.decode(
                token.tokenValue()
            );

            assertAll(
                () -> assertEquals(
                    USER_ID.toString(),
                    jwt.getSubject()
                ),
                () -> assertEquals(
                    ISSUER,
                    jwt.getClaims().get(
                        JwtClaims.ISSUER
                    )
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
                    List.of("ESTUDIANTE"),
                    jwt.getClaims().get(
                        JwtClaims.ROLES
                    )
                ),
                () -> assertEquals(
                    "LOCAL",
                    jwt.getClaims().get(
                        JwtClaims.AUTH_ORIGIN
                    )
                ),
                () -> assertEquals(
                    Boolean.FALSE,
                    jwt.getClaims().get(
                        JwtClaims.PASSWORD_CHANGE_REQUIRED
                    )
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
        });
    }

    @Test
    void debeConservarCambioObligatorioDePassword() {

        contextoValido().run(context -> {

            assertThat(context).hasNotFailed();

            JwtService service =
                context.getBean(JwtService.class);

            JwtDecoder decoder =
                context.getBean(JwtDecoder.class);

            AccessToken token =
                service.generarAccessToken(
                    crearAuthResult(true), sesionDePrueba()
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
        });
    }

    @Test
    void debeUtilizarIssuerYAudiencePersonalizados() {

        contextoValido()
            .withPropertyValues(
                "app.jwt.issuer=custom-issuer",
                "app.jwt.audience=custom-audience"
            )
            .run(context -> {

                assertThat(context).hasNotFailed();

                JwtService service =
                    context.getBean(JwtService.class);

                JwtDecoder decoder =
                    context.getBean(JwtDecoder.class);

                AccessToken token =
                    service.generarAccessToken(
                        crearAuthResult(false), sesionDePrueba()
                    );

                Jwt jwt = decoder.decode(
                    token.tokenValue()
                );

                assertEquals(
                    "custom-issuer",
                    jwt.getClaims().get(
                        JwtClaims.ISSUER
                    )
                );

                assertEquals(
                    List.of("custom-audience"),
                    jwt.getAudience()
                );
            });
    }

    @Test
    void debeRechazarArranqueSinSecreto() {

        contextRunner.run(context -> {

            assertThat(context).hasFailed();

            assertThat(context.getStartupFailure())
                .hasRootCauseInstanceOf(
                    JwtConfigurationException.class
                )
                .hasStackTraceContaining(
                    "JWT_SECRET es obligatorio"
                );
        });
    }

    @Test
    void debeRechazarSecretoVacio() {

        contextRunner
            .withPropertyValues(
                "app.jwt.secret="
            )
            .run(context -> {

                assertThat(context).hasFailed();

                assertThat(context.getStartupFailure())
                    .hasRootCauseInstanceOf(
                        JwtConfigurationException.class
                    )
                    .hasStackTraceContaining(
                        "JWT_SECRET es obligatorio"
                    );
            });
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "%%%INVALIDO%%%",
        "clave-no-base64",
        "a",
        "===="
    })
    void debeRechazarSecretoBase64Invalido(
        String secret
    ) {

        contextRunner
            .withPropertyValues(
                "app.jwt.secret=" + secret
            )
            .run(context -> {

                assertThat(context).hasFailed();

                assertThat(context.getStartupFailure())
                    .hasRootCauseInstanceOf(
                        JwtConfigurationException.class
                    )
                    .hasStackTraceContaining(
                        "Base64 valido"
                    );
            });
    }

    @ParameterizedTest
    @ValueSource(ints = {
        1,
        8,
        16,
        24,
        31
    })
    void debeRechazarClavesInsuficientes(
        int length
    ) {

        contextRunner
            .withPropertyValues(
                "app.jwt.secret="
                    + generarSecreto(length)
            )
            .run(context -> {

                assertThat(context).hasFailed();

                assertThat(context.getStartupFailure())
                    .hasRootCauseInstanceOf(
                        JwtConfigurationException.class
                    )
                    .hasStackTraceContaining(
                        "al menos 32 bytes"
                    );
            });
    }

    @ParameterizedTest
    @ValueSource(ints = {
        -1,
        0,
        1,
        14,
        16,
        30,
        60
    })
    void debeRechazarExpiracionIncompatible(
        int expiration
    ) {

        contextoValido()
            .withPropertyValues(
                "app.jwt.expiracion-minutos="
                    + expiration
            )
            .run(context -> {

                assertThat(context).hasFailed();

                assertThat(context.getStartupFailure())
                    .hasRootCauseInstanceOf(
                        JwtConfigurationException.class
                    )
                    .hasStackTraceContaining(
                        "JWT_EXPIRACION_MINUTOS"
                    );
            });
    }

    @Test
    void debeRechazarIssuerVacio() {

        contextoValido()
            .withPropertyValues(
                "app.jwt.issuer="
            )
            .run(context -> {

                assertThat(context).hasFailed();

                assertThat(context.getStartupFailure())
                    .hasRootCauseInstanceOf(
                        JwtConfigurationException.class
                    )
                    .hasStackTraceContaining(
                        "JWT_ISSUER"
                    );
            });
    }

    @Test
    void debeRechazarAudienceVacia() {

        contextoValido()
            .withPropertyValues(
                "app.jwt.audience="
            )
            .run(context -> {

                assertThat(context).hasFailed();

                assertThat(context.getStartupFailure())
                    .hasRootCauseInstanceOf(
                        JwtConfigurationException.class
                    )
                    .hasStackTraceContaining(
                        "JWT_AUDIENCE"
                    );
            });
    }

    @Test
    void debeRechazarIssuerConEspaciosInternos() {

        contextoValido()
            .withPropertyValues(
                "app.jwt.issuer=issuer invalido"
            )
            .run(context -> {

                assertThat(context).hasFailed();

                assertThat(context.getStartupFailure())
                    .hasRootCauseInstanceOf(
                        JwtConfigurationException.class
                    )
                    .hasStackTraceContaining(
                        "JWT_ISSUER"
                    );
            });
    }

    @Test
    void debeRechazarAudienceConEspaciosInternos() {

        contextoValido()
            .withPropertyValues(
                "app.jwt.audience=audience invalida"
            )
            .run(context -> {

                assertThat(context).hasFailed();

                assertThat(context.getStartupFailure())
                    .hasRootCauseInstanceOf(
                        JwtConfigurationException.class
                    )
                    .hasStackTraceContaining(
                        "JWT_AUDIENCE"
                    );
            });
    }

    @Test
    void noDebeExponerSecretoEnRepresentaciones() {

        contextoValido().run(context -> {

            assertThat(context).hasNotFailed();

            AppProperties properties =
                context.getBean(AppProperties.class);

            assertFalse(
                properties.toString()
                    .contains(TEST_SECRET)
            );

            assertFalse(
                properties.jwt().toString()
                    .contains(TEST_SECRET)
            );
        });
    }

    @Test
    void noDebeExponerSecretoInvalidoEnErrorDeConfiguracion() {

        String invalidSecret =
            "secreto-confidencial-invalido%%%";

        contextRunner
            .withPropertyValues(
                "app.jwt.secret=" + invalidSecret
            )
            .run(context -> {

                assertThat(context).hasFailed();

                Throwable failure =
                    context.getStartupFailure();

                assertNotNull(failure);

                assertThat(failure)
                    .hasRootCauseInstanceOf(
                        JwtConfigurationException.class
                    );

                Throwable current = failure;

                while (current != null) {

                    String message =
                        current.getMessage();

                    if (message != null) {

                        assertFalse(
                            message.contains(
                                invalidSecret
                            )
                        );
                    }

                    current = current.getCause();
                }
            });
    }

    @Test
    void debeMantenerBeansCriptograficosSingleton() {

        contextoValido().run(context -> {

            assertThat(context).hasNotFailed();

            assertSame(
                context.getBean(JwtEncoder.class),
                context.getBean(JwtEncoder.class)
            );

            assertSame(
                context.getBean(JwtDecoder.class),
                context.getBean(JwtDecoder.class)
            );

            assertSame(
                context.getBean(SecretKey.class),
                context.getBean(SecretKey.class)
            );
        });
    }

    private ApplicationContextRunner contextoValido() {

        return contextRunner.withPropertyValues(
            "app.jwt.secret=" + TEST_SECRET
        );
    }

    private AuthResult crearAuthResult(
        boolean passwordChangeRequired
    ) {

        return new AuthResult(
            USER_ID,
            "estudiante@example.com",
            Set.of(Rol.ESTUDIANTE),
            AuthOrigen.LOCAL,
            passwordChangeRequired
        );
    }

    private static RefreshTokenResult sesionDePrueba() {
        return new RefreshTokenResult(USER_ID, SESSION_ID, "A".repeat(43),
            NOW, NOW.plusSeconds(28800));
    }

    private static String generarSecreto(
        int length
    ) {

        byte[] bytes = new byte[length];

        new SecureRandom().nextBytes(bytes);

        return Base64.getEncoder()
            .encodeToString(bytes);
    }

    @org.springframework.boot.test.context.TestConfiguration(proxyBeanMethods = false)
    @EnableConfigurationProperties(AppProperties.class)
    @Import({
        JwtConfig.class,
        JwtPropertiesValidator.class,
        JwtService.class
    })
    static class TestConfiguration {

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
    }
}
