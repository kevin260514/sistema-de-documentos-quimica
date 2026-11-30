
package ec.edu.uce.fq.pasantias.config;

import ec.edu.uce.fq.pasantias.auth.exception.RefreshTokenConfigurationException;
import ec.edu.uce.fq.pasantias.auth.refresh.RefreshTokenPropertiesValidator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class RefreshTokenConfigTest {

    private RefreshTokenConfig config;

    private RefreshTokenPropertiesValidator validator;

    @BeforeEach
    void prepararPrueba() {

        config = new RefreshTokenConfig();

        validator = new RefreshTokenPropertiesValidator();
    }

    @Test
    @DisplayName("Debe construir una duracion de ocho horas")
    void debeConstruirDuracionValida() {

        AppProperties properties =
            crearProperties(8);

        Duration resultado =
            config.refreshTokenDuration(
                properties,
                validator
            );

        assertEquals(
            Duration.ofHours(8),
            resultado
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {
        -1,
        0,
        1,
        7,
        9,
        24,
        48,
        Integer.MAX_VALUE
    })
    @DisplayName("Debe impedir configuraciones con duraciones invalidas")
    void debeRechazarConfiguracionInvalida(
        int horas
    ) {

        AppProperties properties =
            crearProperties(horas);

        assertThrows(
            RefreshTokenConfigurationException.class,
            () -> config.refreshTokenDuration(
                properties,
                validator
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una configuracion refresh token nula")
    void debeRechazarRefreshTokenNulo() {

        AppProperties properties =
            new AppProperties(
                crearJwtProperties(),
                crearStorageProperties(),
                null
            );

        assertThrows(
            RefreshTokenConfigurationException.class,
            () -> config.refreshTokenDuration(
                properties,
                validator
            )
        );
    }

    @Test
    @DisplayName("El constructor compatible debe utilizar ocho horas")
    void debeMantenerCompatibilidadConConstructorOriginal() {

        AppProperties properties =
            new AppProperties(
                crearJwtProperties(),
                crearStorageProperties()
            );

        assertNotNull(
            properties.refreshToken()
        );

        assertEquals(
            8,
            properties.refreshToken().expirationHours()
        );

        assertEquals(
            Duration.ofHours(8),
            config.refreshTokenDuration(
                properties,
                validator
            )
        );
    }

    @Test
    @DisplayName("Debe mantener independiente la duracion del JWT")
    void debeMantenerIndependenciaDelJwt() {

        AppProperties properties =
            crearProperties(8);

        Duration refreshTokenDuration =
            config.refreshTokenDuration(
                properties,
                validator
            );

        assertAll(
            () -> assertEquals(
                15,
                properties.jwt().expiracionMinutos()
            ),
            () -> assertEquals(
                Duration.ofHours(8),
                refreshTokenDuration
            )
        );
    }

    // =====================================================
    // TEST HELPERS
    // =====================================================

    private AppProperties crearProperties(
        int horas
    ) {

        return new AppProperties(
            crearJwtProperties(),
            crearStorageProperties(),
            new AppProperties.RefreshToken(horas)
        );
    }

    private AppProperties.Jwt crearJwtProperties() {

        return new AppProperties.Jwt(
            "test-secret",
            15,
            "pasantias-fq-test",
            "pasantias-fq-api-test"
        );
    }

    private AppProperties.Storage crearStorageProperties() {

        return new AppProperties.Storage(
            "./test-storage",
            10
        );
    }
}
