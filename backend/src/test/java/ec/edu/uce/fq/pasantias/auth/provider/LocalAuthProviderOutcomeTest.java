
package ec.edu.uce.fq.pasantias.auth.provider;

import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationOutcome;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationStatus;
import ec.edu.uce.fq.pasantias.auth.policy.PasswordPolicy;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import ec.edu.uce.fq.pasantias.usuario.Usuario;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LocalAuthProviderOutcomeTest {

    private static final String CORREO =
        "usuario@example.com";

    private static final String PASSWORD =
        "Password-de-prueba";

    private static final String PASSWORD_HASH =
        construirHashCanonico(12);

    private static final String DUMMY_HASH =
        "$2a$12$"
            + "B".repeat(21)
            + "O"
            + "B".repeat(30)
            + "C";

    private static final Instant AHORA =
        Instant.parse("2026-11-29T12:00:00Z");

    @Mock
    private PasswordEncoder passwordEncoder;

    private LocalAuthProvider authProvider;

    @BeforeEach
    void configurarProveedor() {

        when(passwordEncoder.encode(anyString()))
            .thenReturn(DUMMY_HASH);

        authProvider = new LocalAuthProvider(
            passwordEncoder,
            new PasswordPolicy()
        );
    }

    // Resultados de autenticacion

    @Test
    @DisplayName("Debe devolver SUCCESS para credenciales correctas")
    void debeDevolverSuccess() {

        Usuario usuario = crearUsuario();

        simularPasswordCorrecto();

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        AuthResult resultado =
            outcome.getResult().orElseThrow();

        assertAll(
            () -> assertTrue(
                outcome.isSuccess()
            ),
            () -> assertEquals(
                AuthenticationStatus.SUCCESS,
                outcome.getStatus()
            ),
            () -> assertEquals(
                usuario.getId(),
                resultado.usuarioId()
            ),
            () -> assertEquals(
                CORREO,
                resultado.correo()
            ),
            () -> assertEquals(
                Set.of(Rol.ESTUDIANTE),
                resultado.roles()
            ),
            () -> assertEquals(
                AuthOrigen.LOCAL,
                resultado.authOrigen()
            ),
            () -> assertTrue(
                resultado.debeCambiarPassword()
            )
        );

        verify(passwordEncoder, times(1))
            .matches(PASSWORD, PASSWORD_HASH);

        verify(passwordEncoder, never())
            .matches(PASSWORD, DUMMY_HASH);
    }

    @Test
    @DisplayName("Debe devolver INVALID_CREDENTIALS para una contrasena incorrecta")
    void debeDevolverInvalidCredentials() {

        when(passwordEncoder.matches(
            PASSWORD,
            PASSWORD_HASH
        )).thenReturn(false);

        AuthenticationOutcome outcome =
            evaluarUsuario(crearUsuario());

        comprobarRechazo(
            AuthenticationStatus.INVALID_CREDENTIALS,
            outcome
        );

        verify(passwordEncoder)
            .matches(PASSWORD, PASSWORD_HASH);
    }

    @Test
    @DisplayName("Debe devolver USER_NOT_FOUND para usuarios inexistentes")
    void debeDevolverUserNotFound() {

        AuthenticationOutcome outcome =
            evaluarUsuario(null);

        comprobarRechazo(
            AuthenticationStatus.USER_NOT_FOUND,
            outcome
        );

        verify(passwordEncoder)
            .matches(PASSWORD, DUMMY_HASH);

        verify(passwordEncoder, never())
            .matches(PASSWORD, PASSWORD_HASH);
    }

    @Test
    @DisplayName("No debe autenticar mediante el hash ficticio")
    void noDebeAutenticarConHashFicticio() {

        when(passwordEncoder.matches(
            PASSWORD,
            DUMMY_HASH
        )).thenReturn(true);

        AuthenticationOutcome outcome =
            evaluarUsuario(null);

        comprobarRechazo(
            AuthenticationStatus.USER_NOT_FOUND,
            outcome
        );

        verify(passwordEncoder)
            .matches(PASSWORD, DUMMY_HASH);
    }

    // Estado de las cuentas

    @Test
    @DisplayName("Debe devolver ACCOUNT_DISABLED para cuentas desactivadas")
    void debeDevolverAccountDisabled() {

        Usuario usuario = crearUsuario();

        usuario.desactivar();

        simularPasswordCorrecto();

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        comprobarRechazo(
            AuthenticationStatus.ACCOUNT_DISABLED,
            outcome
        );

        verify(passwordEncoder)
            .matches(PASSWORD, PASSWORD_HASH);
    }

    @Test
    @DisplayName("Debe devolver ACCOUNT_LOCKED para bloqueos vigentes")
    void debeDevolverAccountLocked() {

        Usuario usuario = crearUsuario();

        usuario.bloquearHasta(
            AHORA.plus(15, ChronoUnit.MINUTES)
        );

        simularPasswordCorrecto();

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        comprobarRechazo(
            AuthenticationStatus.ACCOUNT_LOCKED,
            outcome
        );
    }

    @Test
    @DisplayName("Debe permitir autenticacion con bloqueo expirado")
    void debePermitirBloqueoExpirado() {

        Usuario usuario = crearUsuario();

        usuario.bloquearHasta(
            AHORA.minusSeconds(1)
        );

        simularPasswordCorrecto();

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        assertTrue(outcome.isSuccess());
    }

    @Test
    @DisplayName("Debe permitir autenticacion en el instante de expiracion")
    void debePermitirInstanteExpiracion() {

        Usuario usuario = crearUsuario();

        usuario.bloquearHasta(AHORA);

        simularPasswordCorrecto();

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        assertTrue(outcome.isSuccess());
    }

    @Test
    @DisplayName("Debe utilizar el instante recibido para evaluar bloqueos")
    void debeUtilizarInstanteRecibido() {

        Usuario usuario = crearUsuario();

        usuario.bloquearHasta(
            AHORA.plusSeconds(60)
        );

        simularPasswordCorrecto();

        AuthenticationOutcome outcome =
            authProvider.evaluarCredenciales(
                crearCredenciales(),
                usuario,
                AHORA.plusSeconds(61)
            );

        assertTrue(outcome.isSuccess());
    }

    // Validaciones tecnicas

    @Test
    @DisplayName("Debe devolver INVALID_PASSWORD_FORMAT para exceso de bytes")
    void debeRechazarExcesoBytes() {

        AuthCredentials credentials =
            new AuthCredentials(
                CORREO,
                "a".repeat(73)
            );

        AuthenticationOutcome outcome =
            authProvider.evaluarCredenciales(
                credentials,
                crearUsuario(),
                AHORA
            );

        comprobarRechazo(
            AuthenticationStatus.INVALID_PASSWORD_FORMAT,
            outcome
        );

        verify(passwordEncoder, never())
            .matches(anyString(), anyString());
    }

    @Test
    @DisplayName("Debe devolver INVALID_PASSWORD_FORMAT para Unicode invalido")
    void debeRechazarUnicodeInvalido() {

        AuthCredentials credentials =
            new AuthCredentials(
                CORREO,
                "\uD800"
            );

        AuthenticationOutcome outcome =
            authProvider.evaluarCredenciales(
                credentials,
                crearUsuario(),
                AHORA
            );

        comprobarRechazo(
            AuthenticationStatus.INVALID_PASSWORD_FORMAT,
            outcome
        );

        verify(passwordEncoder, never())
            .matches(anyString(), anyString());
    }

    @Test
    @DisplayName("Debe detectar inconsistencias entre el usuario y las credenciales")
    void debeRechazarUsuarioNoCorrespondiente() {

        Usuario usuario = crearUsuario();

        AuthCredentials credentials =
            new AuthCredentials(
                "otro@example.com",
                PASSWORD
            );

        IllegalStateException exception =
            assertThrows(
                IllegalStateException.class,
                () -> authProvider.evaluarCredenciales(
                    credentials,
                    usuario,
                    AHORA
                )
            );

        assertAll(
            () -> assertEquals(
                "El usuario recuperado no corresponde a las credenciales",
                exception.getMessage()
            ),
            () -> assertEquals(
                0,
                usuario.getIntentosFallidos()
            ),
            () -> assertNull(
                usuario.getBloqueadoHasta()
            ),
            () -> assertNull(
                usuario.getUltimoAcceso()
            )
        );

        verify(passwordEncoder, never())
            .matches(anyString(), anyString());
    }

    // Validacion de hashes

    @Test
    @DisplayName("Debe devolver INVALID_PASSWORD_HASH para hashes incompatibles")
    void debeRechazarHashIncompatible() {

        Usuario usuario = crearUsuario();

        usuario.cambiarPasswordHash(
            "hash-incompatible"
        );

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        comprobarRechazo(
            AuthenticationStatus.INVALID_PASSWORD_HASH,
            outcome
        );

        verify(passwordEncoder)
            .matches(PASSWORD, DUMMY_HASH);

        verify(passwordEncoder, never())
            .matches(
                PASSWORD,
                "hash-incompatible"
            );
    }

    @Test
    @DisplayName("Debe distinguir un error criptografico de una contrasena incorrecta")
    void debeDistinguirErrorDeHash() {

        when(passwordEncoder.matches(
            PASSWORD,
            PASSWORD_HASH
        )).thenThrow(
            new IllegalArgumentException(
                "Hash incompatible de prueba"
            )
        );

        AuthenticationOutcome outcome =
            evaluarUsuario(crearUsuario());

        comprobarRechazo(
            AuthenticationStatus.INVALID_PASSWORD_HASH,
            outcome
        );

        verify(passwordEncoder)
            .matches(PASSWORD, PASSWORD_HASH);

        verify(passwordEncoder)
            .matches(PASSWORD, DUMMY_HASH);
    }

    @ParameterizedTest
    @ValueSource(ints = {
        15,
        16,
        31
    })
    @DisplayName("Debe rechazar hashes que superan el coste operativo maximo")
    void debeRechazarCosteExcesivo(
        int coste
    ) {

        Usuario usuario = crearUsuario();

        String hashExcesivo =
            construirHashCanonico(coste);

        usuario.cambiarPasswordHash(
            hashExcesivo
        );

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        comprobarRechazo(
            AuthenticationStatus.INVALID_PASSWORD_HASH,
            outcome
        );

        verify(passwordEncoder, never())
            .matches(
                PASSWORD,
                hashExcesivo
            );

        verify(passwordEncoder)
            .matches(PASSWORD, DUMMY_HASH);
    }

    @ParameterizedTest
    @ValueSource(ints = {
        10,
        12,
        14
    })
    @DisplayName("Debe aceptar hashes dentro del rango operativo")
    void debeAceptarCostesPermitidos(
        int coste
    ) {

        Usuario usuario = crearUsuario();

        String hashPermitido =
            construirHashCanonico(coste);

        usuario.cambiarPasswordHash(
            hashPermitido
        );

        when(passwordEncoder.matches(
            PASSWORD,
            hashPermitido
        )).thenReturn(true);

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        assertTrue(outcome.isSuccess());

        verify(passwordEncoder)
            .matches(
                PASSWORD,
                hashPermitido
            );

        verify(passwordEncoder, never())
            .matches(PASSWORD, DUMMY_HASH);
    }

    // Conservacion del estado del usuario

    @Test
    @DisplayName("No debe modificar el estado del usuario autenticado")
    void noDebeModificarUsuarioAutenticado() {

        Usuario usuario = crearUsuario();

        usuario.registrarIntentoFallido();

        Instant bloqueoExpirado =
            AHORA.minusSeconds(60);

        usuario.bloquearHasta(
            bloqueoExpirado
        );

        simularPasswordCorrecto();

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        assertAll(
            () -> assertTrue(
                outcome.isSuccess()
            ),
            () -> assertEquals(
                1,
                usuario.getIntentosFallidos()
            ),
            () -> assertEquals(
                bloqueoExpirado,
                usuario.getBloqueadoHasta()
            ),
            () -> assertNull(
                usuario.getUltimoAcceso()
            ),
            () -> assertTrue(
                usuario.isActivo()
            ),
            () -> assertTrue(
                PASSWORD_HASH.equals(
                    usuario.getPasswordHash()
                )
            )
        );
    }

    @Test
    @DisplayName("No debe incrementar intentos ante credenciales incorrectas")
    void noDebeIncrementarIntentosFallidos() {

        Usuario usuario = crearUsuario();

        when(passwordEncoder.matches(
            PASSWORD,
            PASSWORD_HASH
        )).thenReturn(false);

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        comprobarRechazo(
            AuthenticationStatus.INVALID_CREDENTIALS,
            outcome
        );

        assertAll(
            () -> assertEquals(
                0,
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
    @DisplayName("Debe devolver INVALID_AUTH_ORIGIN para un origen incompatible")
    void debeRechazarOrigenIncompatible() {

        Usuario usuario = mock(Usuario.class);

        when(usuario.getCorreo())
            .thenReturn(CORREO);

        when(usuario.getPasswordHash())
            .thenReturn(PASSWORD_HASH);

        when(usuario.isActivo())
            .thenReturn(true);

        when(usuario.getAuthOrigen())
            .thenReturn(null);

        simularPasswordCorrecto();

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        comprobarRechazo(
            AuthenticationStatus.INVALID_AUTH_ORIGIN,
            outcome
        );
    }

    @Test
    @DisplayName("Debe conservar la prioridad del bloqueo sobre la contrasena incorrecta")
    void debePriorizarCuentaBloqueada() {

        Usuario usuario = crearUsuario();

        usuario.bloquearHasta(
            AHORA.plusSeconds(60)
        );

        when(passwordEncoder.matches(
            PASSWORD,
            PASSWORD_HASH
        )).thenReturn(false);

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        comprobarRechazo(
            AuthenticationStatus.ACCOUNT_LOCKED,
            outcome
        );
    }

    // Validacion del contrato

    @Test
    @DisplayName("Debe rechazar credenciales nulas")
    void debeRechazarCredencialesNulas() {

        assertThrows(
            NullPointerException.class,
            () -> authProvider.evaluarCredenciales(
                null,
                crearUsuario(),
                AHORA
            )
        );

        verify(passwordEncoder, never())
            .matches(anyString(), anyString());
    }

    @Test
    @DisplayName("Debe rechazar un instante de referencia nulo")
    void debeRechazarInstanteNulo() {

        assertThrows(
            NullPointerException.class,
            () -> authProvider.evaluarCredenciales(
                crearCredenciales(),
                crearUsuario(),
                null
            )
        );

        verify(passwordEncoder, never())
            .matches(anyString(), anyString());
    }

    // Metodos auxiliares

    private static String construirHashCanonico(
        int coste
    ) {

        return "$2a$"
            + String.format(
                Locale.ROOT,
                "%02d",
                coste
            )
            + "$"
            + "A".repeat(21)
            + "."
            + "A".repeat(30)
            + ".";
    }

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

    private AuthCredentials crearCredenciales() {

        return new AuthCredentials(
            CORREO,
            PASSWORD
        );
    }

    private AuthenticationOutcome evaluarUsuario(
        Usuario usuario
    ) {

        return authProvider.evaluarCredenciales(
            crearCredenciales(),
            usuario,
            AHORA
        );
    }

    private void simularPasswordCorrecto() {

        when(passwordEncoder.matches(
            PASSWORD,
            PASSWORD_HASH
        )).thenReturn(true);
    }

    private void comprobarRechazo(
        AuthenticationStatus status,
        AuthenticationOutcome outcome
    ) {

        assertAll(
            () -> assertFalse(
                outcome.isSuccess()
            ),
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
