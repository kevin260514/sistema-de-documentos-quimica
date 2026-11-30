
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.exception.AuthConfigurationException;
import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthParameters;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationOutcome;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationStatus;
import ec.edu.uce.fq.pasantias.auth.provider.AuthProvider;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataAccessResourceFailureException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthenticationTransactionServiceTest {

    private static final String CORREO =
        "usuario@example.com";

    private static final String PASSWORD =
        "Password-de-prueba";

    private static final String PASSWORD_HASH =
        "$2a$12$"
            + "A".repeat(21)
            + "."
            + "A".repeat(30)
            + ".";

    private static final Instant AHORA =
        Instant.parse("2026-11-29T12:00:00Z");

    private static final AuthParameters PARAMETROS =
        new AuthParameters(5, 15);

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private AuthProvider authProvider;

    @Mock
    private AuthParameterService authParameterService;

    @Mock
    private AuthenticationLockPolicy authenticationLockPolicy;

    private AuthenticationTransactionService
        transactionService;

    private AuthCredentials credentials;

    @BeforeEach
    void configurarServicio() {

        credentials = new AuthCredentials(
            CORREO,
            PASSWORD
        );

        transactionService =
            new AuthenticationTransactionService(
                usuarioRepository,
                authProvider,
                authParameterService,
                authenticationLockPolicy,
                Clock.fixed(AHORA, ZoneOffset.UTC),
                org.mockito.Mockito.mock(RefreshTokenIssuer.class)
            );
    }

    // =====================================================
    // AUTENTICACIONES EXITOSAS
    // =====================================================

    @Test
    @DisplayName("Debe registrar un acceso exitoso")
    void debeRegistrarAccesoExitoso() {

        Usuario usuario = crearUsuario();

        simularUsuario(usuario, PARAMETROS);
        simularResultadoExitoso(usuario);

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        assertAll(
            () -> assertTrue(outcome.isSuccess()),
            () -> assertEquals(
                AHORA,
                usuario.getUltimoAcceso()
            ),
            () -> assertEquals(
                0,
                usuario.getIntentosFallidos()
            ),
            () -> assertNull(
                usuario.getBloqueadoHasta()
            ),
            () -> assertEquals(
                usuario.getId(),
                outcome.getResult()
                    .orElseThrow()
                    .usuarioId()
            )
        );
    }

    @Test
    @DisplayName("Debe restablecer intentos despues de un acceso exitoso")
    void debeRestablecerIntentosFallidos() {

        Usuario usuario = crearUsuario();

        registrarIntentos(usuario, 4);

        simularUsuario(usuario, PARAMETROS);
        simularResultadoExitoso(usuario);

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        assertAll(
            () -> assertTrue(outcome.isSuccess()),
            () -> assertEquals(
                0,
                usuario.getIntentosFallidos()
            ),
            () -> assertEquals(
                AHORA,
                usuario.getUltimoAcceso()
            )
        );
    }

    @Test
    @DisplayName("Debe eliminar un bloqueo expirado tras un acceso exitoso")
    void debeEliminarBloqueoExpirado() {

        Usuario usuario = crearUsuario();

        registrarIntentos(usuario, 5);

        usuario.bloquearHasta(
            AHORA.minusSeconds(1)
        );

        simularUsuario(usuario, PARAMETROS);
        simularResultadoExitoso(usuario);

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        assertAll(
            () -> assertTrue(outcome.isSuccess()),
            () -> assertEquals(
                0,
                usuario.getIntentosFallidos()
            ),
            () -> assertNull(
                usuario.getBloqueadoHasta()
            ),
            () -> assertEquals(
                AHORA,
                usuario.getUltimoAcceso()
            )
        );
    }

    // =====================================================
    // INTENTOS FALLIDOS
    // =====================================================

    @Test
    @DisplayName("Debe incrementar el contador ante una contrasena incorrecta")
    void debeIncrementarIntentosFallidos() {

        Usuario usuario = crearUsuario();

        simularUsuario(usuario, PARAMETROS);

        simularRechazo(
            usuario,
            AuthenticationStatus.INVALID_CREDENTIALS
        );

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        comprobarRechazo(
            AuthenticationStatus.INVALID_CREDENTIALS,
            outcome
        );

        assertAll(
            () -> assertEquals(
                1,
                usuario.getIntentosFallidos()
            ),
            () -> assertNull(
                usuario.getBloqueadoHasta()
            ),
            () -> assertNull(
                usuario.getUltimoAcceso()
            )
        );
    }

    @Test
    @DisplayName("No debe bloquear antes de alcanzar el umbral")
    void noDebeBloquearAntesDelUmbral() {

        Usuario usuario = crearUsuario();

        registrarIntentos(usuario, 3);

        simularUsuario(usuario, PARAMETROS);

        simularRechazo(
            usuario,
            AuthenticationStatus.INVALID_CREDENTIALS
        );

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        comprobarRechazo(
            AuthenticationStatus.INVALID_CREDENTIALS,
            outcome
        );

        assertAll(
            () -> assertEquals(
                4,
                usuario.getIntentosFallidos()
            ),
            () -> assertFalse(
                usuario.estaBloqueado(AHORA)
            )
        );
    }

    @Test
    @DisplayName("Debe bloquear la cuenta al alcanzar cinco intentos")
    void debeBloquearAlAlcanzarUmbral() {

        Usuario usuario = crearUsuario();

        registrarIntentos(usuario, 4);

        simularUsuario(usuario, PARAMETROS);

        simularRechazo(
            usuario,
            AuthenticationStatus.INVALID_CREDENTIALS
        );

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        comprobarRechazo(
            AuthenticationStatus.ACCOUNT_NEWLY_LOCKED,
            outcome
        );

        assertAll(
            () -> assertEquals(
                5,
                usuario.getIntentosFallidos()
            ),
            () -> assertTrue(
                usuario.estaBloqueado(AHORA)
            ),
            () -> assertEquals(
                AHORA.plus(15, ChronoUnit.MINUTES),
                usuario.getBloqueadoHasta()
            )
        );
    }

    @Test
    @DisplayName("Debe utilizar los parametros personalizados")
    void debeUtilizarParametrosPersonalizados() {

        Usuario usuario = crearUsuario();

        registrarIntentos(usuario, 6);

        AuthParameters parametrosPersonalizados =
            new AuthParameters(7, 30);

        simularUsuario(
            usuario,
            parametrosPersonalizados
        );

        simularRechazo(
            usuario,
            AuthenticationStatus.INVALID_CREDENTIALS
        );

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        comprobarRechazo(
            AuthenticationStatus.ACCOUNT_NEWLY_LOCKED,
            outcome
        );

        assertAll(
            () -> assertEquals(
                7,
                usuario.getIntentosFallidos()
            ),
            () -> assertEquals(
                AHORA.plus(30, ChronoUnit.MINUTES),
                usuario.getBloqueadoHasta()
            )
        );
    }

    @Test
    @DisplayName("Debe aplicar los limites operativos minimos")
    void debeAplicarLimitesMinimos() {

        Usuario usuario = crearUsuario();

        registrarIntentos(usuario, 2);

        simularUsuario(
            usuario,
            new AuthParameters(3, 5)
        );

        simularRechazo(
            usuario,
            AuthenticationStatus.INVALID_CREDENTIALS
        );

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        comprobarRechazo(
            AuthenticationStatus.ACCOUNT_NEWLY_LOCKED,
            outcome
        );

        assertAll(
            () -> assertEquals(
                3,
                usuario.getIntentosFallidos()
            ),
            () -> assertEquals(
                AHORA.plus(5, ChronoUnit.MINUTES),
                usuario.getBloqueadoHasta()
            )
        );
    }

    @Test
    @DisplayName("Debe aplicar los limites operativos maximos")
    void debeAplicarLimitesMaximos() {

        Usuario usuario = crearUsuario();

        registrarIntentos(usuario, 9);

        simularUsuario(
            usuario,
            new AuthParameters(10, 60)
        );

        simularRechazo(
            usuario,
            AuthenticationStatus.INVALID_CREDENTIALS
        );

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        comprobarRechazo(
            AuthenticationStatus.ACCOUNT_NEWLY_LOCKED,
            outcome
        );

        assertAll(
            () -> assertEquals(
                10,
                usuario.getIntentosFallidos()
            ),
            () -> assertEquals(
                AHORA.plus(60, ChronoUnit.MINUTES),
                usuario.getBloqueadoHasta()
            )
        );
    }

    // =====================================================
    // GESTION DE BLOQUEOS
    // =====================================================

    @Test
    @DisplayName("No debe incrementar intentos durante un bloqueo vigente")
    void noDebeIncrementarDuranteBloqueo() {

        Usuario usuario = crearUsuario();

        registrarIntentos(usuario, 5);

        Instant bloqueoOriginal =
            AHORA.plusSeconds(600);

        usuario.bloquearHasta(bloqueoOriginal);

        simularUsuario(usuario, PARAMETROS);

        simularRechazo(
            usuario,
            AuthenticationStatus.ACCOUNT_LOCKED
        );

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        comprobarRechazo(
            AuthenticationStatus.ACCOUNT_LOCKED,
            outcome
        );

        assertAll(
            () -> assertEquals(
                5,
                usuario.getIntentosFallidos()
            ),
            () -> assertEquals(
                bloqueoOriginal,
                usuario.getBloqueadoHasta()
            ),
            () -> assertNull(
                usuario.getUltimoAcceso()
            )
        );
    }

    @Test
    @DisplayName("Debe iniciar un nuevo ciclo tras expirar el bloqueo")
    void debeIniciarNuevoCiclo() {

        Usuario usuario = crearUsuario();

        registrarIntentos(usuario, 5);

        usuario.bloquearHasta(
            AHORA.minusSeconds(1)
        );

        simularUsuario(usuario, PARAMETROS);

        simularRechazo(
            usuario,
            AuthenticationStatus.INVALID_CREDENTIALS
        );

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        comprobarRechazo(
            AuthenticationStatus.INVALID_CREDENTIALS,
            outcome
        );

        assertAll(
            () -> assertEquals(
                1,
                usuario.getIntentosFallidos()
            ),
            () -> assertNull(
                usuario.getBloqueadoHasta()
            ),
            () -> assertFalse(
                usuario.estaBloqueado(AHORA)
            )
        );
    }

    @Test
    @DisplayName("Debe reiniciar el ciclo en el instante exacto de expiracion")
    void debeReiniciarEnInstanteExpiracion() {

        Usuario usuario = crearUsuario();

        registrarIntentos(usuario, 5);

        usuario.bloquearHasta(AHORA);

        simularUsuario(usuario, PARAMETROS);

        simularRechazo(
            usuario,
            AuthenticationStatus.INVALID_CREDENTIALS
        );

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        comprobarRechazo(
            AuthenticationStatus.INVALID_CREDENTIALS,
            outcome
        );

        assertAll(
            () -> assertEquals(
                1,
                usuario.getIntentosFallidos()
            ),
            () -> assertNull(
                usuario.getBloqueadoHasta()
            )
        );
    }

    @Test
    @DisplayName("Debe bloquear nuevamente cuando el nuevo ciclo alcanza su umbral")
    void debeBloquearEnNuevoCiclo() {

        Usuario usuario = crearUsuario();

        registrarIntentos(usuario, 5);

        usuario.bloquearHasta(
            AHORA.minusSeconds(1)
        );

        simularUsuario(
            usuario,
            new AuthParameters(3, 15)
        );

        simularRechazo(
            usuario,
            AuthenticationStatus.INVALID_CREDENTIALS
        );

        AuthenticationOutcome primerIntento =
            transactionService.autenticar(credentials);

        comprobarRechazo(
            AuthenticationStatus.INVALID_CREDENTIALS,
            primerIntento
        );

        assertEquals(
            1,
            usuario.getIntentosFallidos()
        );

        AuthenticationOutcome segundoIntento =
            transactionService.autenticar(credentials);

        comprobarRechazo(
            AuthenticationStatus.INVALID_CREDENTIALS,
            segundoIntento
        );

        assertEquals(
            2,
            usuario.getIntentosFallidos()
        );

        AuthenticationOutcome tercerIntento =
            transactionService.autenticar(credentials);

        comprobarRechazo(
            AuthenticationStatus.ACCOUNT_NEWLY_LOCKED,
            tercerIntento
        );

        assertAll(
            () -> assertEquals(
                3,
                usuario.getIntentosFallidos()
            ),
            () -> assertEquals(
                AHORA.plus(15, ChronoUnit.MINUTES),
                usuario.getBloqueadoHasta()
            )
        );
    }

    @Test
    @DisplayName("Debe aplicar un umbral reducido a los intentos acumulados")
    void debeAplicarUmbralReducido() {

        Usuario usuario = crearUsuario();

        registrarIntentos(usuario, 4);

        simularUsuario(
            usuario,
            new AuthParameters(3, 15)
        );

        simularRechazo(
            usuario,
            AuthenticationStatus.INVALID_CREDENTIALS
        );

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        comprobarRechazo(
            AuthenticationStatus.ACCOUNT_NEWLY_LOCKED,
            outcome
        );

        assertAll(
            () -> assertEquals(
                5,
                usuario.getIntentosFallidos()
            ),
            () -> assertEquals(
                AHORA.plus(15, ChronoUnit.MINUTES),
                usuario.getBloqueadoHasta()
            )
        );
    }

    // =====================================================
    // RECHAZOS QUE NO MODIFICAN EL CONTADOR
    // =====================================================

    @Test
    @DisplayName("No debe modificar una cuenta desactivada")
    void noDebeModificarCuentaDesactivada() {

        Usuario usuario = crearUsuario();

        registrarIntentos(usuario, 2);

        usuario.desactivar();

        simularUsuario(usuario, PARAMETROS);

        simularRechazo(
            usuario,
            AuthenticationStatus.ACCOUNT_DISABLED
        );

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        comprobarRechazo(
            AuthenticationStatus.ACCOUNT_DISABLED,
            outcome
        );

        assertAll(
            () -> assertEquals(
                2,
                usuario.getIntentosFallidos()
            ),
            () -> assertFalse(usuario.isActivo()),
            () -> assertNull(
                usuario.getUltimoAcceso()
            )
        );
    }

    @ParameterizedTest
    @EnumSource(
        value = AuthenticationStatus.class,
        names = {
            "INVALID_PASSWORD_HASH",
            "INVALID_AUTH_ORIGIN"
        }
    )
    @DisplayName("No debe incrementar intentos por errores internos de credenciales")
    void noDebeIncrementarPorOtrosRechazos(
        AuthenticationStatus status
    ) {

        Usuario usuario = crearUsuario();

        registrarIntentos(usuario, 2);

        simularUsuario(usuario, PARAMETROS);
        simularRechazo(usuario, status);

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        comprobarRechazo(status, outcome);

        assertAll(
            () -> assertEquals(
                2,
                usuario.getIntentosFallidos()
            ),
            () -> assertNull(
                usuario.getBloqueadoHasta()
            ),
            () -> assertNull(
                usuario.getUltimoAcceso()
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar usuarios inexistentes")
    void debeRechazarUsuarioInexistente() {

        simularUsuario(null, PARAMETROS);

        simularRechazo(
            null,
            AuthenticationStatus.USER_NOT_FOUND
        );

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        comprobarRechazo(
            AuthenticationStatus.USER_NOT_FOUND,
            outcome
        );

        verify(usuarioRepository)
            .findByCorreoForUpdate(CORREO);

        verifyNoMoreInteractions(usuarioRepository);
    }

    @Test
    @DisplayName("Debe rechazar formatos invalidos antes de consultar PostgreSQL")
    void debeRechazarFormatoInvalido() {

        when(authProvider
            .validarCredenciales(credentials))
            .thenReturn(false);

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        comprobarRechazo(
            AuthenticationStatus.INVALID_PASSWORD_FORMAT,
            outcome
        );

        verifyNoInteractions(
            usuarioRepository,
            authParameterService,
            authenticationLockPolicy
        );

        verify(authProvider)
            .validarCredenciales(credentials);

        verifyNoMoreInteractions(authProvider);
    }

    // =====================================================
    // ERRORES DE CONFIGURACION E INFRAESTRUCTURA
    // =====================================================

    @Test
    @DisplayName("Debe propagar errores de configuracion")
    void debePropagarErrorConfiguracion() {

        when(authProvider
            .validarCredenciales(credentials))
            .thenReturn(true);

        AuthConfigurationException error =
            new AuthConfigurationException(
                "Configuracion invalida de prueba"
            );

        when(authParameterService.obtenerParametros())
            .thenThrow(error);

        AuthConfigurationException resultado =
            assertThrows(
                AuthConfigurationException.class,
                () -> transactionService
                    .autenticar(credentials)
            );

        assertSame(error, resultado);

        verify(authenticationLockPolicy)
            .aplicar();

        verifyNoInteractions(usuarioRepository);

        verify(authProvider)
            .validarCredenciales(credentials);

        verifyNoMoreInteractions(authProvider);
    }

    @Test
    @DisplayName("Debe propagar errores del repositorio")
    void debePropagarErrorRepositorio() {

        when(authProvider
            .validarCredenciales(credentials))
            .thenReturn(true);

        when(authParameterService.obtenerParametros())
            .thenReturn(PARAMETROS);

        DataAccessResourceFailureException error =
            new DataAccessResourceFailureException(
                "Error de conexion de prueba"
            );

        when(usuarioRepository
            .findByCorreoForUpdate(CORREO))
            .thenThrow(error);

        DataAccessResourceFailureException resultado =
            assertThrows(
                DataAccessResourceFailureException.class,
                () -> transactionService
                    .autenticar(credentials)
            );

        assertSame(error, resultado);

        verify(authenticationLockPolicy)
            .aplicar();

        verify(authProvider)
            .validarCredenciales(credentials);

        verifyNoMoreInteractions(authProvider);
    }

    @Test
    @DisplayName("Debe propagar errores inesperados del proveedor")
    void debePropagarErrorProveedor() {

        Usuario usuario = crearUsuario();

        simularUsuario(usuario, PARAMETROS);

        IllegalStateException error =
            new IllegalStateException(
                "Error interno de prueba"
            );

        when(authProvider.evaluarCredenciales(
            credentials,
            usuario,
            AHORA
        )).thenThrow(error);

        IllegalStateException resultado =
            assertThrows(
                IllegalStateException.class,
                () -> transactionService
                    .autenticar(credentials)
            );

        assertSame(error, resultado);

        assertEquals(
            0,
            usuario.getIntentosFallidos()
        );
    }

    @Test
    @DisplayName("Debe rechazar credenciales nulas")
    void debeRechazarCredencialesNulas() {

        assertThrows(
            NullPointerException.class,
            () -> transactionService.autenticar(null)
        );

        verifyNoInteractions(
            usuarioRepository,
            authProvider,
            authParameterService,
            authenticationLockPolicy
        );
    }

    // =====================================================
    // VERIFICACION DE RESPONSABILIDADES
    // =====================================================

    @Test
    @DisplayName("Debe utilizar la consulta con bloqueo pesimista")
    void debeUtilizarConsultaConBloqueo() {

        Usuario usuario = crearUsuario();

        simularUsuario(usuario, PARAMETROS);
        simularResultadoExitoso(usuario);

        transactionService.autenticar(credentials);

        verify(usuarioRepository, times(1))
            .findByCorreoForUpdate(CORREO);

        verifyNoMoreInteractions(usuarioRepository);

        verify(authProvider, times(1))
            .evaluarCredenciales(
                credentials,
                usuario,
                AHORA
            );

        verify(authParameterService, times(1))
            .obtenerParametros();

        verify(authenticationLockPolicy, times(1))
            .aplicar();
    }

    @Test
    @DisplayName("Debe conservar roles y cambio obligatorio de contrasena")
    void debeConservarInformacionAutenticada() {

        Usuario usuario = crearUsuario();

        usuario.asignarRol(Rol.SECRETARIO);

        simularUsuario(usuario, PARAMETROS);
        simularResultadoExitoso(usuario);

        AuthResult resultado = transactionService
            .autenticar(credentials)
            .getResult()
            .orElseThrow();

        assertAll(
            () -> assertEquals(
                Set.of(
                    Rol.ESTUDIANTE,
                    Rol.SECRETARIO
                ),
                resultado.roles()
            ),
            () -> assertTrue(
                resultado.debeCambiarPassword()
            ),
            () -> assertEquals(
                AuthOrigen.LOCAL,
                resultado.authOrigen()
            )
        );
    }

    // =====================================================
    // POLITICA DE BLOQUEOS Y TIEMPOS DE ESPERA
    // =====================================================

    @Test
    @DisplayName("Debe aplicar la politica de bloqueo una sola vez")
    void debeAplicarPoliticaBloqueoUnaVez() {

        Usuario usuario = crearUsuario();

        simularUsuario(usuario, PARAMETROS);
        simularResultadoExitoso(usuario);

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        assertTrue(outcome.isSuccess());

        verify(authenticationLockPolicy, times(1))
            .aplicar();

        verifyNoMoreInteractions(
            authenticationLockPolicy
        );
    }

    @Test
    @DisplayName("Debe aplicar la politica antes de consultar parametros y bloquear al usuario")
    void debeRespetarOrdenDeOperaciones() {

        Usuario usuario = crearUsuario();

        simularUsuario(usuario, PARAMETROS);
        simularResultadoExitoso(usuario);

        AuthenticationOutcome outcome =
            transactionService.autenticar(credentials);

        assertTrue(outcome.isSuccess());

        InOrder orden = inOrder(
            authProvider,
            authenticationLockPolicy,
            authParameterService,
            usuarioRepository
        );

        orden.verify(authProvider)
            .validarCredenciales(credentials);

        orden.verify(authenticationLockPolicy)
            .aplicar();

        orden.verify(authParameterService)
            .obtenerParametros();

        orden.verify(usuarioRepository)
            .findByCorreoForUpdate(CORREO);

        orden.verify(authProvider)
            .evaluarCredenciales(
                credentials,
                usuario,
                AHORA
            );

        orden.verifyNoMoreInteractions();
    }

    @Test
    @DisplayName("Debe interrumpir la autenticacion si falla la politica de bloqueo")
    void debeInterrumpirAutenticacionSiFallaPolitica() {

        when(authProvider
            .validarCredenciales(credentials))
            .thenReturn(true);

        DataAccessResourceFailureException error =
            new DataAccessResourceFailureException(
                "Error al configurar lock_timeout"
            );

        doThrow(error)
            .when(authenticationLockPolicy)
            .aplicar();

        DataAccessResourceFailureException resultado =
            assertThrows(
                DataAccessResourceFailureException.class,
                () -> transactionService
                    .autenticar(credentials)
            );

        assertSame(error, resultado);

        verify(authProvider)
            .validarCredenciales(credentials);

        verify(authenticationLockPolicy)
            .aplicar();

        verifyNoInteractions(
            authParameterService,
            usuarioRepository
        );

        verifyNoMoreInteractions(authProvider);
    }

    @Test
    @DisplayName("Debe propagar un timeout de bloqueo sin evaluar la contrasena")
    void debePropagarTimeoutDeBloqueo() {

        when(authProvider
            .validarCredenciales(credentials))
            .thenReturn(true);

        when(authParameterService.obtenerParametros())
            .thenReturn(PARAMETROS);

        CannotAcquireLockException error =
            new CannotAcquireLockException(
                "Tiempo de espera de bloqueo superado"
            );

        when(usuarioRepository
            .findByCorreoForUpdate(CORREO))
            .thenThrow(error);

        CannotAcquireLockException resultado =
            assertThrows(
                CannotAcquireLockException.class,
                () -> transactionService
                    .autenticar(credentials)
            );

        assertSame(error, resultado);

        verify(authenticationLockPolicy)
            .aplicar();

        verify(usuarioRepository)
            .findByCorreoForUpdate(CORREO);

        verify(authProvider)
            .validarCredenciales(credentials);

        verifyNoMoreInteractions(authProvider);
    }

    // =====================================================
    // METODOS AUXILIARES
    // =====================================================

    private Usuario crearUsuario() {

        Usuario usuario = new Usuario(
            "0000000001",
            "Usuario",
            "Prueba",
            CORREO,
            PASSWORD_HASH,
            AHORA
        );

        usuario.asignarRol(Rol.ESTUDIANTE);

        return usuario;
    }

    private void registrarIntentos(
        Usuario usuario,
        int cantidad
    ) {

        for (int i = 0; i < cantidad; i++) {

            usuario.registrarIntentoFallido();
        }
    }

    private void simularUsuario(
        Usuario usuario,
        AuthParameters parametros
    ) {

        when(authProvider
            .validarCredenciales(credentials))
            .thenReturn(true);

        when(authParameterService.obtenerParametros())
            .thenReturn(parametros);

        when(usuarioRepository
            .findByCorreoForUpdate(CORREO))
            .thenReturn(
                Optional.ofNullable(usuario)
            );
    }

    private void simularResultadoExitoso(
        Usuario usuario
    ) {

        AuthResult resultado = new AuthResult(
            usuario.getId(),
            usuario.getCorreo(),
            usuario.getRoles(),
            usuario.getAuthOrigen(),
            usuario.isDebeCambiarPassword()
        );

        when(authProvider.evaluarCredenciales(
            credentials,
            usuario,
            AHORA
        )).thenReturn(
            AuthenticationOutcome.success(resultado)
        );
    }

    private void simularRechazo(
        Usuario usuario,
        AuthenticationStatus status
    ) {

        when(authProvider.evaluarCredenciales(
            credentials,
            usuario,
            AHORA
        )).thenReturn(
            AuthenticationOutcome.failure(status)
        );
    }

    private void comprobarRechazo(
        AuthenticationStatus status,
        AuthenticationOutcome outcome
    ) {

        assertAll(
            () -> assertFalse(outcome.isSuccess()),
            () -> assertEquals(
                status,
                outcome.getStatus()
            ),
            () -> assertTrue(
                outcome.getResult().isEmpty()
            )
        );
    }
}
