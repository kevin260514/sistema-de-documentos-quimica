
package ec.edu.uce.fq.pasantias.auth.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthenticationLockPolicyTest {

    private static final String TIMEOUT_ESPERADO =
        "5000ms";

    @Mock
    private JdbcTemplate jdbcTemplate;

    private AuthenticationLockPolicy lockPolicy;

    @BeforeEach
    void configurarPolitica() {

        lockPolicy = new AuthenticationLockPolicy(
            jdbcTemplate
        );
    }

    // =====================================================
    // CONFIGURACION OPERATIVA
    // =====================================================

    @Test
    @DisplayName("Debe mantener el timeout de bloqueo en cinco segundos")
    void debeMantenerTimeoutBloqueo() {

        assertEquals(
            5000,
            AuthenticationLockPolicy.LOCK_TIMEOUT_MS
        );
    }

    @Test
    @DisplayName("Debe mantener el timeout transaccional en quince segundos")
    void debeMantenerTimeoutTransaccional() {

        assertEquals(
            15,
            AuthenticationLockPolicy
                .TRANSACTION_TIMEOUT_SECONDS
        );
    }

    @Test
    @DisplayName("El timeout de bloqueo debe ser inferior al timeout transaccional")
    void debeMantenerLimitesCoherentes() {

        long timeoutTransaccionalMs =
            AuthenticationLockPolicy
                .TRANSACTION_TIMEOUT_SECONDS * 1000L;

        assertAll(
            () -> assertTrue(
                AuthenticationLockPolicy.LOCK_TIMEOUT_MS > 0
            ),
            () -> assertTrue(
                AuthenticationLockPolicy
                    .TRANSACTION_TIMEOUT_SECONDS > 0
            ),
            () -> assertTrue(
                AuthenticationLockPolicy.LOCK_TIMEOUT_MS
                    < timeoutTransaccionalMs
            )
        );
    }

    // =====================================================
    // EJECUCION DE LA POLITICA
    // =====================================================

    @Test
    @DisplayName("Debe ejecutar correctamente la configuracion del lock_timeout")
    void debeConfigurarLockTimeout() {

        when(jdbcTemplate.queryForObject(
            anyString(),
            eq(String.class),
            eq(TIMEOUT_ESPERADO)
        )).thenReturn("5s");

        assertDoesNotThrow(
            () -> lockPolicy.aplicar()
        );

        verify(jdbcTemplate, times(1))
            .queryForObject(
                anyString(),
                eq(String.class),
                eq(TIMEOUT_ESPERADO)
            );

        verifyNoMoreInteractions(jdbcTemplate);
    }

    @Test
    @DisplayName("Debe utilizar una configuracion local a la transaccion")
    void debeUtilizarConfiguracionLocal() {

        ArgumentCaptor<String> sqlCaptor =
            ArgumentCaptor.forClass(String.class);

        lockPolicy.aplicar();

        verify(jdbcTemplate)
            .queryForObject(
                sqlCaptor.capture(),
                eq(String.class),
                eq(TIMEOUT_ESPERADO)
            );

        String sqlNormalizado =
            sqlCaptor.getValue()
                .replaceAll("\\s+", "")
                .toLowerCase(Locale.ROOT);

        assertEquals(
            "selectset_config('lock_timeout',?,true)",
            sqlNormalizado
        );
    }

    @Test
    @DisplayName("Debe utilizar una consulta SQL parametrizada")
    void debeUtilizarConsultaParametrizada() {

        ArgumentCaptor<String> sqlCaptor =
            ArgumentCaptor.forClass(String.class);

        ArgumentCaptor<String> valorCaptor =
            ArgumentCaptor.forClass(String.class);

        lockPolicy.aplicar();

        verify(jdbcTemplate)
            .queryForObject(
                sqlCaptor.capture(),
                eq(String.class),
                valorCaptor.capture()
            );

        String sql = sqlCaptor.getValue();

        assertAll(
            () -> assertTrue(
                sql.contains("?")
            ),
            () -> assertFalse(
                sql.contains(TIMEOUT_ESPERADO)
            ),
            () -> assertEquals(
                TIMEOUT_ESPERADO,
                valorCaptor.getValue()
            )
        );
    }

    @Test
    @DisplayName("Debe aplicar la politica en cada invocacion")
    void debeAplicarPoliticaEnCadaInvocacion() {

        lockPolicy.aplicar();
        lockPolicy.aplicar();

        verify(jdbcTemplate, times(2))
            .queryForObject(
                anyString(),
                eq(String.class),
                eq(TIMEOUT_ESPERADO)
            );

        verifyNoMoreInteractions(jdbcTemplate);
    }

    // =====================================================
    // CONTRATO TRANSACCIONAL
    // =====================================================

    @Test
    @DisplayName("La politica debe declarar una transaccion obligatoria")
    void debeDeclararTransaccionObligatoria()
            throws NoSuchMethodException {

        Method metodo =
            AuthenticationLockPolicy.class
                .getMethod("aplicar");

        Transactional anotacion =
            metodo.getAnnotation(
                Transactional.class
            );

        assertNotNull(anotacion);

        assertEquals(
            Propagation.MANDATORY,
            anotacion.propagation()
        );
    }

    @Test
    @DisplayName("La autenticacion debe declarar una transaccion independiente")
    void debeDeclararTransaccionIndependiente()
            throws NoSuchMethodException {

        Method metodo =
            AuthenticationTransactionService.class
                .getMethod(
                    "autenticar",
                    ec.edu.uce.fq.pasantias.auth.model
                        .AuthCredentials.class
                );

        Transactional anotacion =
            metodo.getAnnotation(
                Transactional.class
            );

        assertNotNull(anotacion);

        assertAll(
            () -> assertEquals(
                Propagation.REQUIRES_NEW,
                anotacion.propagation()
            ),
            () -> assertEquals(
                AuthenticationLockPolicy
                    .TRANSACTION_TIMEOUT_SECONDS,
                anotacion.timeout()
            )
        );
    }

    // =====================================================
    // ERRORES DE INFRAESTRUCTURA
    // =====================================================

    @Test
    @DisplayName("Debe propagar errores de acceso a PostgreSQL")
    void debePropagarErrorInfraestructura() {

        DataAccessResourceFailureException error =
            new DataAccessResourceFailureException(
                "Error de conexion de prueba"
            );

        when(jdbcTemplate.queryForObject(
            anyString(),
            eq(String.class),
            eq(TIMEOUT_ESPERADO)
        )).thenThrow(error);

        DataAccessResourceFailureException resultado =
            assertThrows(
                DataAccessResourceFailureException.class,
                () -> lockPolicy.aplicar()
            );

        assertSame(
            error,
            resultado
        );

        verify(jdbcTemplate, times(1))
            .queryForObject(
                anyString(),
                eq(String.class),
                eq(TIMEOUT_ESPERADO)
            );

        verifyNoMoreInteractions(jdbcTemplate);
    }

    @Test
    @DisplayName("No debe ocultar errores inesperados")
    void noDebeOcultarErroresInesperados() {

        IllegalStateException error =
            new IllegalStateException(
                "Error inesperado de prueba"
            );

        when(jdbcTemplate.queryForObject(
            anyString(),
            eq(String.class),
            eq(TIMEOUT_ESPERADO)
        )).thenThrow(error);

        IllegalStateException resultado =
            assertThrows(
                IllegalStateException.class,
                () -> lockPolicy.aplicar()
            );

        assertSame(
            error,
            resultado
        );
    }

    // =====================================================
    // VALIDACION DEL CONSTRUCTOR
    // =====================================================

    @Test
    @DisplayName("Debe rechazar un JdbcTemplate nulo")
    void debeRechazarJdbcTemplateNulo() {

        NullPointerException exception =
            assertThrows(
                NullPointerException.class,
                () -> new AuthenticationLockPolicy(null)
            );

        assertEquals(
            "jdbcTemplate",
            exception.getMessage()
        );
    }
}
