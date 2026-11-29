
package ec.edu.uce.fq.pasantias.auth.provider;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidCredentialsException;
import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LocalAuthProviderIntegrationTest
        extends JpaIntegrationTestSupport {

    private static final String CEDULA = "0000000001";

    private static final String CORREO =
        "usuario@example.com";

    private static final String PASSWORD =
        "Password-de-prueba-2026";

    private static final String MENSAJE_ERROR =
        "Credenciales invalidas";

    @Autowired
    private AuthProvider authProvider;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private Clock clock;

    @Test
    @DisplayName("Debe autenticar un usuario real de PostgreSQL")
    void debeAutenticarUsuarioPersistido() {

        Usuario usuario = crearUsuario();

        UUID usuarioId = guardarUsuario(usuario);

        AuthResult resultado =
            authProvider.autenticar(crearCredenciales());

        assertAll(
            () -> assertEquals(
                usuarioId,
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
            () -> assertEquals(
                Set.of(Rol.ESTUDIANTE),
                resultado.roles()
            ),
            () -> assertTrue(
                resultado.debeCambiarPassword()
            )
        );
    }

    @Test
    @DisplayName("Debe verificar contrasenas con BCrypt real")
    void debeVerificarPasswordConBCrypt() {

        Usuario usuario = crearUsuario();

        String hash = usuario.getPasswordHash();

        assertAll(
            () -> assertNotEquals(PASSWORD, hash),
            () -> assertTrue(
                passwordEncoder.matches(PASSWORD, hash)
            ),
            () -> assertFalse(
                passwordEncoder.matches(
                    "Password-incorrecto",
                    hash
                )
            )
        );

        guardarUsuario(usuario);

        assertDoesNotThrow(
            () -> authProvider.autenticar(
                crearCredenciales()
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una contrasena incorrecta")
    void debeRechazarPasswordIncorrecto() {

        guardarUsuario(crearUsuario());

        comprobarRechazo(
            new AuthCredentials(
                CORREO,
                "Password-incorrecto"
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar un usuario inexistente")
    void debeRechazarUsuarioInexistente() {

        comprobarRechazo(
            new AuthCredentials(
                "inexistente@example.com",
                PASSWORD
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una cuenta desactivada")
    void debeRechazarCuentaDesactivada() {

        Usuario usuario = crearUsuario();

        usuario.desactivar();

        guardarUsuario(usuario);

        comprobarRechazo(crearCredenciales());
    }

    @Test
    @DisplayName("Debe rechazar una cuenta bloqueada")
    void debeRechazarCuentaBloqueada() {

        Usuario usuario = crearUsuario();

        usuario.bloquearHasta(
            clock.instant().plus(
                15,
                ChronoUnit.MINUTES
            )
        );

        guardarUsuario(usuario);

        comprobarRechazo(crearCredenciales());
    }

    @Test
    @DisplayName("Debe autenticar una cuenta cuyo bloqueo expiro")
    void debePermitirBloqueoExpirado() {

        Usuario usuario = crearUsuario();

        usuario.bloquearHasta(
            clock.instant().minus(
                5,
                ChronoUnit.MINUTES
            )
        );

        UUID usuarioId = guardarUsuario(usuario);

        AuthResult resultado =
            authProvider.autenticar(crearCredenciales());

        assertEquals(
            usuarioId,
            resultado.usuarioId()
        );
    }

    @Test
    @DisplayName("Debe autenticar ignorando mayusculas del correo")
    void debeAutenticarCorreoNormalizado() {

        UUID usuarioId =
            guardarUsuario(crearUsuario());

        AuthCredentials credentials =
            new AuthCredentials(
                "  USUARIO@EXAMPLE.COM  ",
                PASSWORD
            );

        AuthResult resultado =
            authProvider.autenticar(credentials);

        assertEquals(
            usuarioId,
            resultado.usuarioId()
        );
    }

    @Test
    @DisplayName("Debe recuperar multiples roles desde PostgreSQL")
    void debeRecuperarRolesPersistidos() {

        Usuario usuario = crearUsuario();

        usuario.retirarRol(Rol.ESTUDIANTE);
        usuario.asignarRol(Rol.SECRETARIO);
        usuario.asignarRol(Rol.ADMIN);

        guardarUsuario(usuario);

        AuthResult resultado =
            authProvider.autenticar(crearCredenciales());

        assertEquals(
            Set.of(Rol.SECRETARIO, Rol.ADMIN),
            resultado.roles()
        );
    }

    @Test
    @DisplayName("Debe conservar el cambio obligatorio de contrasena")
    void debeConservarCambioObligatorio() {

        Usuario usuario = crearUsuario();

        usuario.exigirCambioPassword();

        guardarUsuario(usuario);

        AuthResult resultado =
            authProvider.autenticar(crearCredenciales());

        assertTrue(
            resultado.debeCambiarPassword()
        );
    }

    @Test
    @DisplayName("Debe conservar el estado de contrasena actualizada")
    void debeConservarPasswordActualizado() {

        Usuario usuario = crearUsuario();

        usuario.cambiarPasswordHash(
            passwordEncoder.encode(PASSWORD)
        );

        guardarUsuario(usuario);

        AuthResult resultado =
            authProvider.autenticar(crearCredenciales());

        assertFalse(
            resultado.debeCambiarPassword()
        );
    }

    @Test
    @DisplayName("No debe modificar el usuario durante la autenticacion")
    void noDebeModificarEstadoUsuario() {

        Usuario usuario = crearUsuario();

        usuario.registrarIntentoFallido();

        UUID usuarioId = guardarUsuario(usuario);

        authProvider.autenticar(crearCredenciales());

        entityManager.flush();
        entityManager.clear();

        Usuario recuperado = usuarioRepository
            .findById(usuarioId)
            .orElseThrow();

        assertAll(
            () -> assertEquals(
                1,
                recuperado.getIntentosFallidos()
            ),
            () -> assertNull(
                recuperado.getUltimoAcceso()
            ),
            () -> assertTrue(
                recuperado.isActivo()
            )
        );
    }

    @Test
    @DisplayName("No debe incrementar intentos fallidos en SPEC-003")
    void noDebeIncrementarIntentosFallidos() {

        UUID usuarioId =
            guardarUsuario(crearUsuario());

        comprobarRechazo(
            new AuthCredentials(
                CORREO,
                "Password-incorrecto"
            )
        );

        entityManager.clear();

        Usuario recuperado = usuarioRepository
            .findById(usuarioId)
            .orElseThrow();

        assertEquals(
            0,
            recuperado.getIntentosFallidos()
        );
    }

    // Metodos auxiliares

    private Usuario crearUsuario() {

        Usuario usuario = new Usuario(
            CEDULA,
            "Usuario",
            "Prueba",
            CORREO,
            passwordEncoder.encode(PASSWORD),
            clock.instant()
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

    private UUID guardarUsuario(Usuario usuario) {

        Usuario persistido =
            usuarioRepository.saveAndFlush(usuario);

        UUID usuarioId = persistido.getId();

        entityManager.clear();

        return usuarioId;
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
