
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.exception.AuthConfigurationException;
import ec.edu.uce.fq.pasantias.auth.model.AuthParameters;
import ec.edu.uce.fq.pasantias.parametro.ParametroSistema;
import ec.edu.uce.fq.pasantias.parametro.ParametroSistemaRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataAccessResourceFailureException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthParameterServiceTest {

    private static final String P09 =
        "INTENTOS_BLOQUEO";

    private static final String P10 =
        "BLOQUEO_MIN";

    private static final Instant AHORA =
        Instant.parse("2026-11-29T12:00:00Z");

    private static final List<String> CLAVES =
        List.of(P09, P10);

    @Mock
    private ParametroSistemaRepository parametroRepository;

    private AuthParameterService authParameterService;

    @BeforeEach
    void configurarServicio() {

        authParameterService =
            new AuthParameterService(
                parametroRepository
            );
    }

    // Configuraciones validas

    @Test
    @DisplayName("Debe recuperar los parametros predeterminados")
    void debeRecuperarParametrosPredeterminados() {

        simularParametros("5", "15");

        AuthParameters parametros =
            authParameterService.obtenerParametros();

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

    @ParameterizedTest
    @CsvSource({
        "3, 5",
        "10, 60",
        "3, 60",
        "10, 5",
        "7, 30"
    })
    @DisplayName("Debe aceptar configuraciones dentro de los limites operativos")
    void debeAceptarConfiguracionesValidas(
        String intentos,
        String minutos
    ) {

        simularParametros(intentos, minutos);

        AuthParameters parametros =
            authParameterService.obtenerParametros();

        assertAll(
            () -> assertEquals(
                Integer.parseInt(intentos),
                parametros.intentosBloqueo()
            ),
            () -> assertEquals(
                Integer.parseInt(minutos),
                parametros.bloqueoMinutos()
            )
        );
    }

    @Test
    @DisplayName("Debe admitir ceros a la izquierda dentro de la longitud permitida")
    void debeAceptarCerosALaIzquierda() {

        simularParametros(
            "00005",
            "000000015"
        );

        AuthParameters parametros =
            authParameterService.obtenerParametros();

        assertAll(
            () -> assertEquals(
                5,
                parametros.intentosBloqueo()
            ),
            () -> assertEquals(
                15,
                parametros.bloqueoMinutos()
            )
        );
    }

    @Test
    @DisplayName("Debe recuperar los parametros independientemente de su orden")
    void debeRecuperarParametrosEnCualquierOrden() {

        when(parametroRepository.findAllById(CLAVES))
            .thenReturn(
                List.of(
                    crearParametro(P10, "15"),
                    crearParametro(P09, "5")
                )
            );

        AuthParameters parametros =
            authParameterService.obtenerParametros();

        assertEquals(
            new AuthParameters(5, 15),
            parametros
        );
    }

    // Parametros inexistentes

    @Test
    @DisplayName("Debe rechazar la ausencia de INTENTOS_BLOQUEO")
    void debeRechazarAusenciaP09() {

        when(parametroRepository.findAllById(CLAVES))
            .thenReturn(
                List.of(
                    crearParametro(P10, "15")
                )
            );

        comprobarErrorConfiguracion(
            "Parametro de autenticacion inexistente: " + P09
        );
    }

    @Test
    @DisplayName("Debe rechazar la ausencia de BLOQUEO_MIN")
    void debeRechazarAusenciaP10() {

        when(parametroRepository.findAllById(CLAVES))
            .thenReturn(
                List.of(
                    crearParametro(P09, "5")
                )
            );

        comprobarErrorConfiguracion(
            "Parametro de autenticacion inexistente: " + P10
        );
    }

    @Test
    @DisplayName("Debe rechazar una configuracion completamente inexistente")
    void debeRechazarAusenciaDeParametros() {

        when(parametroRepository.findAllById(CLAVES))
            .thenReturn(List.of());

        comprobarErrorConfiguracion(
            "Parametro de autenticacion inexistente: " + P09
        );
    }

    // Validacion de formato P09

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
        " ",
        " 5",
        "5 ",
        "+5",
        "-5",
        "5.0",
        "abc",
        "5a",
        "5\n",
        "\uFF15"
    })
    @DisplayName("Debe rechazar formatos invalidos para INTENTOS_BLOQUEO")
    void debeRechazarFormatoInvalidoP09(
        String valor
    ) {

        simularParametros(valor, "15");

        comprobarErrorConfiguracion(
            "Formato numerico invalido para: " + P09
        );
    }

    // Validacion de formato P10

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
        " ",
        " 15",
        "15 ",
        "+15",
        "-15",
        "15.0",
        "abc",
        "15a",
        "15\n",
        "\uFF11\uFF15"
    })
    @DisplayName("Debe rechazar formatos invalidos para BLOQUEO_MIN")
    void debeRechazarFormatoInvalidoP10(
        String valor
    ) {

        simularParametros("5", valor);

        comprobarErrorConfiguracion(
            "Formato numerico invalido para: " + P10
        );
    }

    // Validacion de longitud

    @ParameterizedTest
    @ValueSource(strings = {
        "000005",
        "123456",
        "2147483647",
        "99999999999999999999"
    })
    @DisplayName("Debe rechazar valores P09 superiores a cinco caracteres")
    void debeRechazarLongitudExcesivaP09(
        String valor
    ) {

        simularParametros(valor, "15");

        comprobarErrorConfiguracion(
            "Formato numerico invalido para: " + P09
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "0000000015",
        "1234567890",
        "2147483647",
        "99999999999999999999"
    })
    @DisplayName("Debe rechazar valores P10 superiores a nueve caracteres")
    void debeRechazarLongitudExcesivaP10(
        String valor
    ) {

        simularParametros("5", valor);

        comprobarErrorConfiguracion(
            "Formato numerico invalido para: " + P10
        );
    }

    // Validacion de rangos operativos

    @ParameterizedTest
    @ValueSource(strings = {
        "0",
        "1",
        "2",
        "11",
        "100",
        "32767",
        "99999"
    })
    @DisplayName("Debe rechazar valores P09 fuera del rango operativo")
    void debeRechazarRangoInvalidoP09(
        String valor
    ) {

        simularParametros(valor, "15");

        comprobarErrorConfiguracion(
            "INTENTOS_BLOQUEO fuera del rango permitido"
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "0",
        "1",
        "4",
        "61",
        "120",
        "999999999"
    })
    @DisplayName("Debe rechazar valores P10 fuera del rango operativo")
    void debeRechazarRangoInvalidoP10(
        String valor
    ) {

        simularParametros("5", valor);

        comprobarErrorConfiguracion(
            "BLOQUEO_MIN fuera del rango permitido"
        );
    }

    // Responsabilidades del servicio

    @Test
    @DisplayName("Debe consultar ambos parametros en una sola operacion del repositorio")
    void debeConsultarAmbosParametros() {

        simularParametros("5", "15");

        authParameterService.obtenerParametros();

        verify(parametroRepository, times(1))
            .findAllById(CLAVES);

        verifyNoMoreInteractions(
            parametroRepository
        );
    }

    @Test
    @DisplayName("Debe recuperar los cambios de configuracion sin utilizar cache")
    void debeRecuperarConfiguracionActualizada() {

        when(parametroRepository.findAllById(CLAVES))
            .thenReturn(
                List.of(
                    crearParametro(P09, "5"),
                    crearParametro(P10, "15")
                ),
                List.of(
                    crearParametro(P09, "7"),
                    crearParametro(P10, "30")
                )
            );

        AuthParameters primera =
            authParameterService.obtenerParametros();

        AuthParameters segunda =
            authParameterService.obtenerParametros();

        assertAll(
            () -> assertEquals(
                new AuthParameters(5, 15),
                primera
            ),
            () -> assertEquals(
                new AuthParameters(7, 30),
                segunda
            )
        );

        verify(parametroRepository, times(2))
            .findAllById(CLAVES);
    }

    @Test
    @DisplayName("No debe reutilizar configuraciones anteriores ante parametros invalidos")
    void noDebeUtilizarConfiguracionAnterior() {

        when(parametroRepository.findAllById(CLAVES))
            .thenReturn(
                List.of(
                    crearParametro(P09, "5"),
                    crearParametro(P10, "15")
                ),
                List.of(
                    crearParametro(P09, "100"),
                    crearParametro(P10, "15")
                )
            );

        AuthParameters primera =
            authParameterService.obtenerParametros();

        assertEquals(
            new AuthParameters(5, 15),
            primera
        );

        comprobarErrorConfiguracion(
            "INTENTOS_BLOQUEO fuera del rango permitido"
        );

        verify(parametroRepository, times(2))
            .findAllById(CLAVES);
    }

    // Errores de infraestructura

    @Test
    @DisplayName("Debe propagar errores de infraestructura sin utilizar valores predeterminados")
    void debePropagarErrorRepositorio() {

        DataAccessResourceFailureException error =
            new DataAccessResourceFailureException(
                "Error de conexion de prueba"
            );

        when(parametroRepository.findAllById(CLAVES))
            .thenThrow(error);

        DataAccessResourceFailureException resultado =
            assertThrows(
                DataAccessResourceFailureException.class,
                () -> authParameterService
                    .obtenerParametros()
            );

        assertSame(error, resultado);

        verify(parametroRepository, times(1))
            .findAllById(CLAVES);
    }

    @Test
    @DisplayName("Debe rechazar un repositorio nulo")
    void debeRechazarRepositorioNulo() {

        assertThrows(
            NullPointerException.class,
            () -> new AuthParameterService(null)
        );
    }

    // Metodos auxiliares

    private ParametroSistema crearParametro(
        String clave,
        String valor
    ) {

        return new ParametroSistema(
            clave,
            valor,
            "Parametro de autenticacion de prueba",
            null,
            AHORA
        );
    }

    private void simularParametros(
        String intentos,
        String minutos
    ) {

        when(parametroRepository.findAllById(CLAVES))
            .thenReturn(
                List.of(
                    crearParametro(P09, intentos),
                    crearParametro(P10, minutos)
                )
            );
    }

    private void comprobarErrorConfiguracion(
        String mensajeEsperado
    ) {

        AuthConfigurationException exception =
            assertThrows(
                AuthConfigurationException.class,
                () -> authParameterService
                    .obtenerParametros()
            );

        assertEquals(
            mensajeEsperado,
            exception.getMessage()
        );
    }
}
