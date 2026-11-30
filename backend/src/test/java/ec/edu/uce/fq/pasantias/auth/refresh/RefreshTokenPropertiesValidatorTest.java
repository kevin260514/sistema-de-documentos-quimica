
package ec.edu.uce.fq.pasantias.auth.refresh;

import ec.edu.uce.fq.pasantias.auth.exception.RefreshTokenConfigurationException;
import ec.edu.uce.fq.pasantias.config.AppProperties;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class RefreshTokenPropertiesValidatorTest {

    private RefreshTokenPropertiesValidator validator;

    @BeforeEach
    void prepararPrueba() {

        validator = new RefreshTokenPropertiesValidator();
    }

    @Test
    @DisplayName("Debe aceptar una duracion de ocho horas")
    void debeAceptarDuracionValida() {

        AppProperties.RefreshToken properties =
            new AppProperties.RefreshToken(8);

        Duration resultado =
            validator.validarYObtenerDuracion(properties);

        assertEquals(
            Duration.ofHours(8),
            resultado
        );
    }

    @Test
    @DisplayName("La duracion debe equivaler a 480 minutos")
    void debeObtenerDuracionEnMinutos() {

        Duration resultado =
            validator.validarYObtenerDuracion(
                new AppProperties.RefreshToken(8)
            );

        assertEquals(
            480L,
            resultado.toMinutes()
        );
    }

    @Test
    @DisplayName("La duracion debe equivaler a 28800 segundos")
    void debeObtenerDuracionEnSegundos() {

        Duration resultado =
            validator.validarYObtenerDuracion(
                new AppProperties.RefreshToken(8)
            );

        assertEquals(
            28_800L,
            resultado.getSeconds()
        );
    }

    @Test
    @DisplayName("Debe rechazar configuraciones nulas")
    void debeRechazarConfiguracionNula() {

        assertThrows(
            RefreshTokenConfigurationException.class,
            () -> validator.validarYObtenerDuracion(null)
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {
        Integer.MIN_VALUE,
        -100,
        -24,
        -8,
        -1,
        0
    })
    @DisplayName("Debe rechazar duraciones negativas o iguales a cero")
    void debeRechazarDuracionesNoPositivas(
        int horas
    ) {

        AppProperties.RefreshToken properties =
            new AppProperties.RefreshToken(horas);

        assertThrows(
            RefreshTokenConfigurationException.class,
            () -> validator.validarYObtenerDuracion(
                properties
            )
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {
        1,
        2,
        3,
        4,
        5,
        6,
        7
    })
    @DisplayName("Debe rechazar duraciones inferiores a ocho horas")
    void debeRechazarDuracionesInferiores(
        int horas
    ) {

        AppProperties.RefreshToken properties =
            new AppProperties.RefreshToken(horas);

        assertThrows(
            RefreshTokenConfigurationException.class,
            () -> validator.validarYObtenerDuracion(
                properties
            )
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {
        9,
        10,
        12,
        24,
        48,
        72,
        168,
        720,
        8760,
        Integer.MAX_VALUE
    })
    @DisplayName("Debe rechazar duraciones superiores a ocho horas")
    void debeRechazarDuracionesSuperiores(
        int horas
    ) {

        AppProperties.RefreshToken properties =
            new AppProperties.RefreshToken(horas);

        assertThrows(
            RefreshTokenConfigurationException.class,
            () -> validator.validarYObtenerDuracion(
                properties
            )
        );
    }

    @Test
    @DisplayName("La duracion validada debe ser positiva")
    void debeRetornarDuracionPositiva() {

        Duration resultado =
            validator.validarYObtenerDuracion(
                new AppProperties.RefreshToken(8)
            );

        assertAll(
            () -> assertFalse(resultado.isNegative()),
            () -> assertFalse(resultado.isZero())
        );
    }

    @Test
    @DisplayName("Debe producir resultados consistentes")
    void debeProducirResultadosConsistentes() {

        AppProperties.RefreshToken properties =
            new AppProperties.RefreshToken(8);

        Duration primero =
            validator.validarYObtenerDuracion(properties);

        Duration segundo =
            validator.validarYObtenerDuracion(properties);

        assertEquals(
            primero,
            segundo
        );
    }

    @Test
    @DisplayName("Debe mantener el resultado entre diferentes instancias")
    void debeMantenerConsistenciaEntreInstancias() {

        RefreshTokenPropertiesValidator segundoValidator =
            new RefreshTokenPropertiesValidator();

        AppProperties.RefreshToken properties =
            new AppProperties.RefreshToken(8);

        assertEquals(
            validator.validarYObtenerDuracion(properties),
            segundoValidator.validarYObtenerDuracion(properties)
        );
    }

    @Test
    @DisplayName("Una configuracion invalida no debe afectar validaciones posteriores")
    void configuracionInvalidaNoDebeAfectarValidaciones() {

        assertThrows(
            RefreshTokenConfigurationException.class,
            () -> validator.validarYObtenerDuracion(
                new AppProperties.RefreshToken(24)
            )
        );

        assertEquals(
            Duration.ofHours(8),
            validator.validarYObtenerDuracion(
                new AppProperties.RefreshToken(8)
            )
        );
    }
}
