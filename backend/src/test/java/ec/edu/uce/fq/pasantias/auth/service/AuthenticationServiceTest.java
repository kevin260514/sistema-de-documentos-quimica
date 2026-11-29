
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.exception.AuthConfigurationException;
import ec.edu.uce.fq.pasantias.auth.exception.InvalidCredentialsException;
import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationOutcome;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationStatus;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.TransactionSystemException;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    private static final UUID USUARIO_ID =
        UUID.fromString(
            "00000000-0000-4000-8000-000000000001"
        );

    private static final String CORREO =
        "usuario@example.com";

    private static final String PASSWORD =
        "Password-de-prueba";

    private static final String MENSAJE_ERROR =
        "Credenciales invalidas";

    @Mock
    private AuthenticationTransactionService
        transactionService;

    private AuthenticationService
        authenticationService;

    private AuthCredentials credentials;

    @BeforeEach
    void configurarServicio() {

        authenticationService =
            new AuthenticationService(
                transactionService
            );

        credentials = new AuthCredentials(
            CORREO,
            PASSWORD
        );
    }

    // Autenticaciones exitosas

    @Test
    @DisplayName("Debe devolver el resultado de autenticacion exitoso")
    void debeDevolverResultadoExitoso() {

        AuthResult authResult = crearAuthResult(true);

        simularExito(authResult);

        AuthResult resultado =
            authenticationService.autenticar(credentials);

        assertSame(
            authResult,
            resultado
        );
    }

    @Test
    @DisplayName("Debe conservar la identidad del usuario autenticado")
    void debeConservarIdentidadUsuario() {

        simularExito(crearAuthResult(true));

        AuthResult resultado =
            authenticationService.autenticar(credentials);

        assertAll(
            () -> assertEquals(
                USUARIO_ID,
                resultado.usuarioId()
            ),
            () -> assertEquals(
                CORREO,
                resultado.correo()
            ),
            () -> assertEquals(
                AuthOrigen.LOCAL,
                resultado.authOrigen()
            )
        );
    }

    @Test
    @DisplayName("Debe conservar los roles del usuario")
    void debeConservarRolesUsuario() {

        simularExito(crearAuthResult(true));

        AuthResult resultado =
            authenticationService.autenticar(credentials);

        assertEquals(
            Set.of(
                Rol.ESTUDIANTE,
                Rol.SECRETARIO
            ),
            resultado.roles()
        );
    }

    @Test
    @DisplayName("Debe conservar el cambio obligatorio de contrasena")
    void debeConservarCambioObligatorio() {

        simularExito(crearAuthResult(true));

        AuthResult resultado =
            authenticationService.autenticar(credentials);

        assertTrue(
            resultado.debeCambiarPassword()
        );
    }

    @Test
    @DisplayName("Debe conservar el estado de contrasena actualizada")
    void debeConservarPasswordActualizado() {

        simularExito(crearAuthResult(false));

        AuthResult resultado =
            authenticationService.autenticar(credentials);

        assertFalse(
            resultado.debeCambiarPassword()
        );
    }

    // Rechazos de autenticacion

    @ParameterizedTest
    @EnumSource(
        value = AuthenticationStatus.class,
        names = {"SUCCESS"},
        mode = EnumSource.Mode.EXCLUDE
    )
    @DisplayName("Debe transformar todos los rechazos en una excepcion generica")
    void debeTransformarRechazos(
        AuthenticationStatus status
    ) {

        when(transactionService.autenticar(credentials))
            .thenReturn(
                AuthenticationOutcome.failure(status)
            );

        InvalidCredentialsException exception =
            assertThrows(
                InvalidCredentialsException.class,
                () -> authenticationService
                    .autenticar(credentials)
            );

        assertAll(
            () -> assertEquals(
                MENSAJE_ERROR,
                exception.getMessage()
            ),
            () -> assertFalse(
                exception.getMessage().contains(
                    status.name()
                )
            ),
            () -> assertFalse(
                exception.getMessage().contains(CORREO)
            ),
            () -> assertFalse(
                exception.getMessage().contains(PASSWORD)
            )
        );

        verify(transactionService, times(1))
            .autenticar(credentials);

        verifyNoMoreInteractions(transactionService);
    }

    // Errores de configuracion e infraestructura

    @Test
    @DisplayName("Debe propagar errores de configuracion")
    void debePropagarErrorConfiguracion() {

        AuthConfigurationException error =
            new AuthConfigurationException(
                "Configuracion invalida de prueba"
            );

        when(transactionService.autenticar(credentials))
            .thenThrow(error);

        AuthConfigurationException resultado =
            assertThrows(
                AuthConfigurationException.class,
                () -> authenticationService
                    .autenticar(credentials)
            );

        assertSame(error, resultado);
    }

    @Test
    @DisplayName("Debe propagar errores de acceso a datos")
    void debePropagarErrorAccesoDatos() {

        DataAccessResourceFailureException error =
            new DataAccessResourceFailureException(
                "Error de conexion de prueba"
            );

        when(transactionService.autenticar(credentials))
            .thenThrow(error);

        DataAccessResourceFailureException resultado =
            assertThrows(
                DataAccessResourceFailureException.class,
                () -> authenticationService
                    .autenticar(credentials)
            );

        assertSame(error, resultado);
    }

    @Test
    @DisplayName("Debe propagar errores de confirmacion transaccional")
    void debePropagarErrorTransaccional() {

        TransactionSystemException error =
            new TransactionSystemException(
                "Error de commit de prueba"
            );

        when(transactionService.autenticar(credentials))
            .thenThrow(error);

        TransactionSystemException resultado =
            assertThrows(
                TransactionSystemException.class,
                () -> authenticationService
                    .autenticar(credentials)
            );

        assertSame(error, resultado);
    }

    @Test
    @DisplayName("Debe propagar errores inesperados de programacion")
    void debePropagarErrorInesperado() {

        IllegalStateException error =
            new IllegalStateException(
                "Error interno de prueba"
            );

        when(transactionService.autenticar(credentials))
            .thenThrow(error);

        IllegalStateException resultado =
            assertThrows(
                IllegalStateException.class,
                () -> authenticationService
                    .autenticar(credentials)
            );

        assertSame(error, resultado);
    }

    // Validacion de argumentos y responsabilidades

    @Test
    @DisplayName("Debe rechazar credenciales nulas")
    void debeRechazarCredencialesNulas() {

        assertThrows(
            NullPointerException.class,
            () -> authenticationService.autenticar(null)
        );

        verifyNoInteractions(transactionService);
    }

    @Test
    @DisplayName("Debe rechazar una dependencia transaccional nula")
    void debeRechazarDependenciaNula() {

        assertThrows(
            NullPointerException.class,
            () -> new AuthenticationService(null)
        );
    }

    @Test
    @DisplayName("Debe delegar la autenticacion exactamente una vez")
    void debeDelegarAutenticacionUnaVez() {

        simularExito(crearAuthResult(true));

        authenticationService.autenticar(credentials);

        verify(transactionService, times(1))
            .autenticar(credentials);

        verifyNoMoreInteractions(transactionService);
    }

    // Metodos auxiliares

    private AuthResult crearAuthResult(
        boolean debeCambiarPassword
    ) {

        return new AuthResult(
            USUARIO_ID,
            CORREO,
            Set.of(
                Rol.ESTUDIANTE,
                Rol.SECRETARIO
            ),
            AuthOrigen.LOCAL,
            debeCambiarPassword
        );
    }

    private void simularExito(
        AuthResult resultado
    ) {

        when(transactionService.autenticar(credentials))
            .thenReturn(
                AuthenticationOutcome.success(resultado)
            );
    }
}
