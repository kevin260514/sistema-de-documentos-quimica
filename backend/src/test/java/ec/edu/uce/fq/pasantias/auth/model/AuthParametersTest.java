
package ec.edu.uce.fq.pasantias.auth.model;

import ec.edu.uce.fq.pasantias.auth.exception.AuthConfigurationException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class AuthParametersTest {

    // Configuraciones validas

    @Test
    @DisplayName("Debe aceptar los parametros predeterminados")
    void debeAceptarParametrosPredeterminados() {

        AuthParameters parametros =
            new AuthParameters(5, 15);

        assertAll(
            () -> assertEquals(
                5,
                parametros.intentosBloqueo()
            ),
            () -> assertEquals(
                15,
                parametros.bloqueoMinutos()
            ),
            () -> assertEquals(
                Duration.ofMinutes(15),
                parametros.duracionBloqueo()
            )
        );
    }

    @Test
    @DisplayName("Debe aceptar los limites operativos minimos")
    void debeAceptarLimitesMinimos() {

        AuthParameters parametros =
            new AuthParameters(3, 5);

        assertAll(
            () -> assertEquals(
                3,
                parametros.intentosBloqueo()
            ),
            () -> assertEquals(
                5,
                parametros.bloqueoMinutos()
            ),
            () -> assertEquals(
                Duration.ofMinutes(5),
                parametros.duracionBloqueo()
            )
        );
    }

    @Test
    @DisplayName("Debe aceptar los limites operativos maximos")
    void debeAceptarLimitesMaximos() {

        AuthParameters parametros =
            new AuthParameters(10, 60);

        assertAll(
            () -> assertEquals(
                10,
                parametros.intentosBloqueo()
            ),
            () -> assertEquals(
                60,
                parametros.bloqueoMinutos()
            ),
            () -> assertEquals(
                Duration.ofHours(1),
                parametros.duracionBloqueo()
            )
        );
    }

    @ParameterizedTest
    @CsvSource({
        "3, 60",
        "10, 5",
        "4, 10",
        "6, 20",
        "7, 30",
        "8, 45",
        "9, 59"
    })
    @DisplayName("Debe aceptar combinaciones dentro del rango operativo")
    void debeAceptarCombinacionesValidas(
        int intentos,
        int minutos
    ) {

        AuthParameters parametros =
            assertDoesNotThrow(
                () -> new AuthParameters(
                    intentos,
                    minutos
                )
            );

        assertAll(
            () -> assertEquals(
                intentos,
                parametros.intentosBloqueo()
            ),
            () -> assertEquals(
                minutos,
                parametros.bloqueoMinutos()
            )
        );
    }

    // Validacion de P09

    @ParameterizedTest
    @ValueSource(ints = {
        Integer.MIN_VALUE,
        -1,
        0,
        1,
        2
    })
    @DisplayName("Debe rechazar intentos inferiores al minimo operativo")
    void debeRechazarIntentosInferioresAlMinimo(
        int intentos
    ) {

        AuthConfigurationException exception =
            assertThrows(
                AuthConfigurationException.class,
                () -> new AuthParameters(
                    intentos,
                    15
                )
            );

        assertEquals(
            "INTENTOS_BLOQUEO fuera del rango permitido",
            exception.getMessage()
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {
        11,
        100,
        32767,
        Integer.MAX_VALUE
    })
    @DisplayName("Debe rechazar intentos superiores al maximo operativo")
    void debeRechazarIntentosSuperioresAlMaximo(
        int intentos
    ) {

        AuthConfigurationException exception =
            assertThrows(
                AuthConfigurationException.class,
                () -> new AuthParameters(
                    intentos,
                    15
                )
            );

        assertEquals(
            "INTENTOS_BLOQUEO fuera del rango permitido",
            exception.getMessage()
        );
    }

    // Validacion de P10

    @ParameterizedTest
    @ValueSource(ints = {
        Integer.MIN_VALUE,
        -1,
        0,
        1,
        4
    })
    @DisplayName("Debe rechazar bloqueos inferiores al minimo operativo")
    void debeRechazarBloqueosInferioresAlMinimo(
        int minutos
    ) {

        AuthConfigurationException exception =
            assertThrows(
                AuthConfigurationException.class,
                () -> new AuthParameters(
                    5,
                    minutos
                )
            );

        assertEquals(
            "BLOQUEO_MIN fuera del rango permitido",
            exception.getMessage()
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {
        61,
        120,
        999_999_999,
        Integer.MAX_VALUE
    })
    @DisplayName("Debe rechazar bloqueos superiores al maximo operativo")
    void debeRechazarBloqueosSuperioresAlMaximo(
        int minutos
    ) {

        AuthConfigurationException exception =
            assertThrows(
                AuthConfigurationException.class,
                () -> new AuthParameters(
                    5,
                    minutos
                )
            );

        assertEquals(
            "BLOQUEO_MIN fuera del rango permitido",
            exception.getMessage()
        );
    }

    // Conversion de duracion

    @ParameterizedTest
    @CsvSource({
        "5, 300",
        "15, 900",
        "30, 1800",
        "45, 2700",
        "60, 3600"
    })
    @DisplayName("Debe convertir correctamente los minutos de bloqueo a segundos")
    void debeConvertirDuracionCorrectamente(
        int minutos,
        long segundosEsperados
    ) {

        AuthParameters parametros =
            new AuthParameters(5, minutos);

        Duration duracion =
            parametros.duracionBloqueo();

        assertAll(
            () -> assertEquals(
                segundosEsperados,
                duracion.toSeconds()
            ),
            () -> assertEquals(
                Duration.ofMinutes(minutos),
                duracion
            ),
            () -> assertFalse(
                duracion.isNegative()
            ),
            () -> assertFalse(
                duracion.isZero()
            )
        );
    }

    // Consistencia de constantes

    @Test
    @DisplayName("Debe mantener los limites definidos en SPEC-004")
    void debeMantenerLimitesOperativos() {

        assertAll(
            () -> assertEquals(
                3,
                AuthParameters.MINIMO_INTENTOS
            ),
            () -> assertEquals(
                10,
                AuthParameters.MAXIMO_INTENTOS
            ),
            () -> assertEquals(
                5,
                AuthParameters.MINIMO_BLOQUEO_MINUTOS
            ),
            () -> assertEquals(
                60,
                AuthParameters.MAXIMO_BLOQUEO_MINUTOS
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una configuracion con ambos parametros invalidos")
    void debeRechazarAmbosParametrosInvalidos() {

        assertThrows(
            AuthConfigurationException.class,
            () -> new AuthParameters(0, 0)
        );
    }

    // Contrato del record

    @Test
    @DisplayName("Debe considerar iguales las configuraciones equivalentes")
    void debeConsiderarConfiguracionesIguales() {

        AuthParameters primero =
            new AuthParameters(5, 15);

        AuthParameters segundo =
            new AuthParameters(5, 15);

        assertAll(
            () -> assertEquals(
                primero,
                segundo
            ),
            () -> assertEquals(
                primero.hashCode(),
                segundo.hashCode()
            )
        );
    }

    @Test
    @DisplayName("Debe distinguir configuraciones diferentes")
    void debeDistinguirConfiguracionesDiferentes() {

        AuthParameters primero =
            new AuthParameters(5, 15);

        AuthParameters segundo =
            new AuthParameters(6, 15);

        AuthParameters tercero =
            new AuthParameters(5, 30);

        assertAll(
            () -> assertNotEquals(
                primero,
                segundo
            ),
            () -> assertNotEquals(
                primero,
                tercero
            )
        );
    }
}
