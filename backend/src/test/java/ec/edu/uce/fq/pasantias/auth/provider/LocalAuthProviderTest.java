
package ec.edu.uce.fq.pasantias.auth.provider;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidCredentialsException;
import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LocalAuthProviderTest {

    private static final String CORREO =
        "usuario@example.com";

    private static final String PASSWORD =
        "Password-de-prueba";

    private static final String PASSWORD_HASH =
        "hash-almacenado-de-prueba";

    private static final String DUMMY_HASH =
        "hash-ficticio-de-prueba";

    private static final String MENSAJE_ERROR =
        "Credenciales invalidas";

    private static final Instant AHORA =
        Instant.parse("2026-11-29T12:00:00Z");

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private LocalAuthProvider authProvider;

    @BeforeEach
    void configurarProveedor() {

        Clock clock = Clock.fixed(
            AHORA,
            ZoneOffset.UTC
        );

        when(passwordEncoder.encode(anyString()))
            .thenReturn(DUMMY_HASH);

        authProvider = new LocalAuthProvider(
            usuarioRepository,
            passwordEncoder,
            clock
        );
    }

    @Test
    @DisplayName("Debe identificar el proveedor como LOCAL")
    void debeIdentificarProveedorLocal() {

        assertEquals(
            AuthOrigen.LOCAL,
            authProvider.getOrigen()
        );
    }

    @Test
    @DisplayName("Debe autenticar credenciales validas")
    void debeAutenticarCredencialesValidas() {

        Usuario usuario = crearUsuario();

        simularUsuarioEncontrado(usuario);
        simularPasswordCorrecto();

        AuthResult resultado =
            authProvider.autenticar(crearCredenciales());

        assertAll(
            () -> assertEquals(
                usuario.getId(),
                resultado.usuarioId()
            ),
            () -> assertEquals(
                CORREO,
                resultado.correo()
            ),
            () -> assertEquals(
                AuthOrigen.LOCAL,
                resultado.authOrigen()
            ),
            () -> assertTrue(
                resultado.debeCambiarPassword()
            )
        );

        verify(usuarioRepository)
            .findByCorreoWithRoles(CORREO);

        verify(passwordEncoder)
            .matches(PASSWORD, PASSWORD_HASH);
    }

    @Test
    @DisplayName("Debe rechazar una contrasena incorrecta")
    void debeRechazarPasswordIncorrecto() {

        simularUsuarioEncontrado(crearUsuario());

        when(passwordEncoder.matches(
            PASSWORD,
            PASSWORD_HASH
        )).thenReturn(false);

        comprobarRechazo(crearCredenciales());

        verify(passwordEncoder)
            .matches(PASSWORD, PASSWORD_HASH);
    }

    @Test
    @DisplayName("Debe rechazar usuarios inexistentes")
    void debeRechazarUsuarioInexistente() {

        when(usuarioRepository.findByCorreoWithRoles(CORREO))
            .thenReturn(Optional.empty());

        when(passwordEncoder.matches(PASSWORD, DUMMY_HASH))
            .thenReturn(false);

        comprobarRechazo(crearCredenciales());

        verify(passwordEncoder)
            .matches(PASSWORD, DUMMY_HASH);
    }

    @Test
    @DisplayName("Debe rechazar usuarios inexistentes incluso si coincide el hash ficticio")
    void debeRechazarCoincidenciaConDummyHash() {

        when(usuarioRepository.findByCorreoWithRoles(CORREO))
            .thenReturn(Optional.empty());

        when(passwordEncoder.matches(PASSWORD, DUMMY_HASH))
            .thenReturn(true);

        comprobarRechazo(crearCredenciales());
    }

    @Test
    @DisplayName("Debe rechazar una cuenta desactivada")
    void debeRechazarCuentaDesactivada() {

        Usuario usuario = crearUsuario();

        usuario.desactivar();

        simularUsuarioEncontrado(usuario);
        simularPasswordCorrecto();

        comprobarRechazo(crearCredenciales());

        verify(passwordEncoder)
            .matches(PASSWORD, PASSWORD_HASH);
    }

    @Test
    @DisplayName("Debe rechazar una cuenta con bloqueo vigente")
    void debeRechazarCuentaBloqueada() {

        Usuario usuario = crearUsuario();

        usuario.bloquearHasta(
            AHORA.plus(15, ChronoUnit.MINUTES)
        );

        simularUsuarioEncontrado(usuario);
        simularPasswordCorrecto();

        comprobarRechazo(crearCredenciales());
    }

    @Test
    @DisplayName("Debe permitir autenticacion cuando el bloqueo ha expirado")
    void debePermitirBloqueoExpirado() {

        Usuario usuario = crearUsuario();

        usuario.bloquearHasta(
            AHORA.minusSeconds(1)
        );

        simularUsuarioEncontrado(usuario);
        simularPasswordCorrecto();

        AuthResult resultado =
            authProvider.autenticar(crearCredenciales());

        assertEquals(
            usuario.getId(),
            resultado.usuarioId()
        );
    }

    @Test
    @DisplayName("Debe permitir autenticacion en el instante de expiracion del bloqueo")
    void debePermitirEnInstanteExpiracionBloqueo() {

        Usuario usuario = crearUsuario();

        usuario.bloquearHasta(AHORA);

        simularUsuarioEncontrado(usuario);
        simularPasswordCorrecto();

        AuthResult resultado =
            authProvider.autenticar(crearCredenciales());

        assertEquals(
            usuario.getId(),
            resultado.usuarioId()
        );
    }

    @Test
    @DisplayName("Debe recuperar los roles asignados al usuario")
    void debeRecuperarRoles() {

        Usuario usuario = crearUsuario();

        usuario.asignarRol(Rol.SECRETARIO);
        usuario.asignarRol(Rol.ADMIN);

        simularUsuarioEncontrado(usuario);
        simularPasswordCorrecto();

        AuthResult resultado =
            authProvider.autenticar(crearCredenciales());

        assertEquals(
            Set.of(Rol.SECRETARIO, Rol.ADMIN),
            resultado.roles()
        );
    }

    @Test
    @DisplayName("Debe conservar la exigencia de cambio de contrasena")
    void debeConservarCambioObligatorio() {

        Usuario usuario = crearUsuario();

        usuario.exigirCambioPassword();

        simularUsuarioEncontrado(usuario);
        simularPasswordCorrecto();

        AuthResult resultado =
            authProvider.autenticar(crearCredenciales());

        assertTrue(resultado.debeCambiarPassword());
    }

    @Test
    @DisplayName("Debe conservar el estado de contrasena actualizada")
    void debeConservarPasswordActualizado() {

        Usuario usuario = crearUsuario();

        usuario.cambiarPasswordHash(PASSWORD_HASH);

        simularUsuarioEncontrado(usuario);
        simularPasswordCorrecto();

        AuthResult resultado =
            authProvider.autenticar(crearCredenciales());

        assertFalse(resultado.debeCambiarPassword());
    }

    @Test
    @DisplayName("Debe normalizar el correo antes de consultar al usuario")
    void debeNormalizarCorreo() {

        simularUsuarioEncontrado(crearUsuario());
        simularPasswordCorrecto();

        AuthCredentials credentials = new AuthCredentials(
            "  USUARIO@EXAMPLE.COM  ",
            PASSWORD
        );

        authProvider.autenticar(credentials);

        verify(usuarioRepository)
            .findByCorreoWithRoles(CORREO);
    }

    @Test
    @DisplayName("No debe modificar la contrasena recibida")
    void noDebeModificarPassword() {

        String passwordConEspacios =
            "  Password-de-prueba  ";

        simularUsuarioEncontrado(crearUsuario());

        when(passwordEncoder.matches(
            passwordConEspacios,
            PASSWORD_HASH
        )).thenReturn(true);

        AuthCredentials credentials = new AuthCredentials(
            CORREO,
            passwordConEspacios
        );

        authProvider.autenticar(credentials);

        verify(passwordEncoder)
            .matches(
                passwordConEspacios,
                PASSWORD_HASH
            );
    }

    @Test
    @DisplayName("Debe rechazar credenciales nulas")
    void debeRechazarCredencialesNulas() {

        assertThrows(
            NullPointerException.class,
            () -> authProvider.autenticar(null)
        );

        verifyNoInteractions(usuarioRepository);
    }

    @Test
    @DisplayName("No debe modificar el estado del usuario durante la verificacion")
    void noDebeModificarEstadoUsuario() {

        Usuario usuario = crearUsuario();

        usuario.registrarIntentoFallido();

        simularUsuarioEncontrado(usuario);
        simularPasswordCorrecto();

        authProvider.autenticar(crearCredenciales());

        assertAll(
            () -> assertEquals(
                1,
                usuario.getIntentosFallidos()
            ),
            () -> assertNull(
                usuario.getUltimoAcceso()
            ),
            () -> assertTrue(
                usuario.isActivo()
            )
        );

        verify(usuarioRepository)
            .findByCorreoWithRoles(CORREO);

        verifyNoMoreInteractions(usuarioRepository);
    }

    // Metodos auxiliares

    private Usuario crearUsuario() {

        return new Usuario(
            "0000000001",
            "Usuario",
            "Prueba",
            CORREO,
            PASSWORD_HASH,
            AHORA
        );
    }

    private AuthCredentials crearCredenciales() {

        return new AuthCredentials(
            CORREO,
            PASSWORD
        );
    }

    private void simularUsuarioEncontrado(
        Usuario usuario
    ) {

        when(usuarioRepository.findByCorreoWithRoles(CORREO))
            .thenReturn(Optional.of(usuario));
    }

    private void simularPasswordCorrecto() {

        when(passwordEncoder.matches(
            PASSWORD,
            PASSWORD_HASH
        )).thenReturn(true);
    }

    private void comprobarRechazo(
        AuthCredentials credentials
    ) {

        InvalidCredentialsException exception =
            assertThrows(
                InvalidCredentialsException.class,
                () -> authProvider.autenticar(credentials)
            );

        assertEquals(
            MENSAJE_ERROR,
            exception.getMessage()
        );
    }
}
