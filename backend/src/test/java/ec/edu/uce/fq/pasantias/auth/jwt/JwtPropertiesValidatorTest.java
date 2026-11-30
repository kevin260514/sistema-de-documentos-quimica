
package ec.edu.uce.fq.pasantias.auth.jwt;

import ec.edu.uce.fq.pasantias.auth.exception.JwtConfigurationException;
import ec.edu.uce.fq.pasantias.config.AppProperties;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import javax.crypto.SecretKey;

import java.security.SecureRandom;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class JwtPropertiesValidatorTest {

    private static final String ISSUER =
        "pasantias-fq-test";

    private static final String AUDIENCE =
        "pasantias-fq-api-test";

    private JwtPropertiesValidator validator;

    @BeforeEach
    void setUp() {

        validator = new JwtPropertiesValidator();
    }

    @Test
    void debeAceptarConfiguracionValida() {

        String secret = generarSecreto(32);

        AppProperties.Jwt properties =
            crearPropiedades(secret, 15, ISSUER, AUDIENCE);

        SecretKey key =
            validator.validarYConstruirClave(properties);

        assertNotNull(key);

        assertEquals(
            "HmacSHA256",
            key.getAlgorithm()
        );

        assertArrayEquals(
            Base64.getDecoder().decode(secret),
            key.getEncoded()
        );
    }

    @Test
    void debeRechazarConfiguracionNula() {

        assertThrows(
            JwtConfigurationException.class,
            () -> validator.validarYConstruirClave(null)
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "\t", "\n"})
    void debeRechazarSecretoAusente(String secret) {

        AppProperties.Jwt properties =
            crearPropiedades(secret, 15, ISSUER, AUDIENCE);

        JwtConfigurationException exception =
            assertThrows(
                JwtConfigurationException.class,
                () -> validator.validarYConstruirClave(
                    properties
                )
            );

        assertTrue(
            exception.getMessage().contains("JWT_SECRET")
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "%%%INVALIDO%%%",
        "clave-no-base64",
        "a",
        "====",
        "abc def",
        "YWJj\nZGVm"
    })
    void debeRechazarBase64Invalido(String secret) {

        AppProperties.Jwt properties =
            crearPropiedades(secret, 15, ISSUER, AUDIENCE);

        JwtConfigurationException exception =
            assertThrows(
                JwtConfigurationException.class,
                () -> validator.validarYConstruirClave(
                    properties
                )
            );

        assertTrue(
            exception.getMessage().contains("Base64")
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 8, 16, 24, 30, 31})
    void debeRechazarClavesInferioresA256Bits(
        int longitud
    ) {

        AppProperties.Jwt properties =
            crearPropiedades(
                generarSecreto(longitud),
                15,
                ISSUER,
                AUDIENCE
            );

        assertThrows(
            JwtConfigurationException.class,
            () -> validator.validarYConstruirClave(
                properties
            )
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {32, 33, 48, 64, 128})
    void debeAceptarLongitudesPermitidas(
        int longitud
    ) {

        String secret = generarSecreto(longitud);

        AppProperties.Jwt properties =
            crearPropiedades(
                secret,
                15,
                ISSUER,
                AUDIENCE
            );

        SecretKey key =
            validator.validarYConstruirClave(properties);

        assertEquals(
            longitud,
            key.getEncoded().length
        );

        assertArrayEquals(
            Base64.getDecoder().decode(secret),
            key.getEncoded()
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {
        Integer.MIN_VALUE,
        -1,
        0,
        1,
        5,
        14,
        16,
        30,
        60,
        1440,
        Integer.MAX_VALUE
    })
    void debeRechazarExpiracionesIncompatibles(
        int expiracion
    ) {

        AppProperties.Jwt properties =
            crearPropiedades(
                generarSecreto(32),
                expiracion,
                ISSUER,
                AUDIENCE
            );

        JwtConfigurationException exception =
            assertThrows(
                JwtConfigurationException.class,
                () -> validator.validarYConstruirClave(
                    properties
                )
            );

        assertTrue(
            exception.getMessage()
                .contains("JWT_EXPIRACION_MINUTOS")
        );
    }

    @Test
    void debeAceptarExpiracionDe15Minutos() {

        AppProperties.Jwt properties =
            crearPropiedades(
                generarSecreto(32),
                15,
                ISSUER,
                AUDIENCE
            );

        assertDoesNotThrow(
            () -> validator.validarYConstruirClave(
                properties
            )
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
        " ",
        "   ",
        "\t",
        "\n",
        " issuer",
        "issuer ",
        "issuer invalido",
        "issuer\tinvalido",
        "issuer\ninvalido",
        "issuer\u0000invalido",
        "issuer\u00A0invalido",
        "issuer\u2003invalido"
    })
    void debeRechazarEmisoresInvalidos(
        String issuer
    ) {

        AppProperties.Jwt properties =
            crearPropiedades(
                generarSecreto(32),
                15,
                issuer,
                AUDIENCE
            );

        JwtConfigurationException exception =
            assertThrows(
                JwtConfigurationException.class,
                () -> validator.validarYConstruirClave(
                    properties
                )
            );

        assertTrue(
            exception.getMessage().contains("JWT_ISSUER")
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
        " ",
        "   ",
        "\t",
        "\n",
        " audience",
        "audience ",
        "audience invalida",
        "audience\tinvalida",
        "audience\ninvalida",
        "audience\u0000invalida",
        "audience\u00A0invalida",
        "audience\u2003invalida"
    })
    void debeRechazarAudienciasInvalidas(
        String audience
    ) {

        AppProperties.Jwt properties =
            crearPropiedades(
                generarSecreto(32),
                15,
                ISSUER,
                audience
            );

        JwtConfigurationException exception =
            assertThrows(
                JwtConfigurationException.class,
                () -> validator.validarYConstruirClave(
                    properties
                )
            );

        assertTrue(
            exception.getMessage().contains("JWT_AUDIENCE")
        );
    }

    @Test
    void debeAceptarEmisorYAudienciaPersonalizados() {

        AppProperties.Jwt properties =
            crearPropiedades(
                generarSecreto(32),
                15,
                "pasantias-fq-development",
                "pasantias-fq-api-development"
            );

        assertDoesNotThrow(
            () -> validator.validarYConstruirClave(
                properties
            )
        );
    }

    @Test
    void noDebeExponerSecretoEnRepresentacionJwt() {

        String secret = generarSecreto(32);

        AppProperties.Jwt properties =
            crearPropiedades(secret, 15, ISSUER, AUDIENCE);

        assertEquals(
            "Jwt[REDACTED]",
            properties.toString()
        );

        assertFalse(
            properties.toString().contains(secret)
        );
    }

    @Test
    void noDebeExponerSecretoEnAppProperties() {

        String secret = generarSecreto(32);

        AppProperties.Jwt jwtProperties =
            crearPropiedades(secret, 15, ISSUER, AUDIENCE);

        AppProperties properties =
            new AppProperties(
                jwtProperties,
                new AppProperties.Storage(
                    "./data/test",
                    10
                )
            );

        assertEquals(
            "AppProperties[REDACTED]",
            properties.toString()
        );

        assertFalse(
            properties.toString().contains(secret)
        );
    }

    @Test
    void noDebeExponerSecretoInvalidoEnExcepciones() {

        String secret = "secreto-privado-invalido%%%";

        AppProperties.Jwt properties =
            crearPropiedades(secret, 15, ISSUER, AUDIENCE);

        JwtConfigurationException exception =
            assertThrows(
                JwtConfigurationException.class,
                () -> validator.validarYConstruirClave(
                    properties
                )
            );

        assertFalse(
            exception.getMessage().contains(secret)
        );

        assertNull(
            exception.getCause()
        );
    }

    @Test
    void debeConservarConstantesDeSeguridad() {

        assertEquals(
            32,
            JwtPropertiesValidator.MINIMUM_KEY_BYTES
        );

        assertEquals(
            15,
            JwtPropertiesValidator.EXPIRATION_MINUTES
        );
    }

    @Test
    void debeConstruirClavesIndependientes() {

        String firstSecret = generarSecreto(32);

        String secondSecret = generarSecreto(32);

        SecretKey firstKey =
            validator.validarYConstruirClave(
                crearPropiedades(
                    firstSecret,
                    15,
                    ISSUER,
                    AUDIENCE
                )
            );

        SecretKey secondKey =
            validator.validarYConstruirClave(
                crearPropiedades(
                    secondSecret,
                    15,
                    ISSUER,
                    AUDIENCE
                )
            );

        assertNotEquals(
            firstKey,
            secondKey
        );
    }

    private AppProperties.Jwt crearPropiedades(
        String secret,
        int expiracion,
        String issuer,
        String audience
    ) {

        return new AppProperties.Jwt(
            secret,
            expiracion,
            issuer,
            audience
        );
    }

    private String generarSecreto(int longitud) {

        byte[] bytes = new byte[longitud];

        new SecureRandom().nextBytes(bytes);

        return Base64.getEncoder()
            .encodeToString(bytes);
    }
}
