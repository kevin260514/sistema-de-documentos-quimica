
package ec.edu.uce.fq.pasantias.auth.provider;

import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationOutcome;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationStatus;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class LocalAuthProviderIntegrationTest
        extends JpaIntegrationTestSupport {

    private static final String CEDULA =
        "0000000001";

    private static final String CORREO =
        "usuario@example.com";

    private static final String PASSWORD =
        "Password-de-prueba-2026";

    private static final String PASSWORD_INCORRECTO =
        "Password-incorrecto-2026";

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
    @DisplayName("Debe evaluar correctamente credenciales reales")
    void debeEvaluarCredencialesReales() {

        Usuario usuario = crearUsuario();

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        assertTrue(outcome.isSuccess());

        AuthResult resultado =
            outcome.getResult().orElseThrow();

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
            () -> assertEquals(
                Set.of(Rol.ESTUDIANTE),
                resultado.roles()
            )
        );
    }

    @Test
    @DisplayName("Debe verificar hashes BCrypt reales con coste 12")
    void debeVerificarBCryptReal() {

        Usuario usuario = crearUsuario();

        String hash = usuario.getPasswordHash();

        assertAll(
            () -> assertEquals(
                60,
                hash.length()
            ),
            () -> assertTrue(
                hash.matches(
                    "\\$2[aby]\\$12\\$[./A-Za-z0-9]{53}"
                )
            ),
            () -> assertTrue(
                passwordEncoder.matches(
                    PASSWORD,
                    hash
                )
            ),
            () -> assertFalse(
                PASSWORD.equals(hash)
            )
        );

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        assertTrue(outcome.isSuccess());
    }

    @Test
    @DisplayName("Debe rechazar una contrasena incorrecta")
    void debeRechazarPasswordIncorrecto() {

        Usuario usuario = crearUsuario();

        AuthenticationOutcome outcome =
            authProvider.evaluarCredenciales(
                new AuthCredentials(
                    CORREO,
                    PASSWORD_INCORRECTO
                ),
                usuario,
                clock.instant()
            );

        comprobarRechazo(
            AuthenticationStatus.INVALID_CREDENTIALS,
            outcome
        );
    }

    @Test
    @DisplayName("Debe rechazar usuarios inexistentes")
    void debeRechazarUsuarioInexistente() {

        Usuario usuario = usuarioRepository
            .findByCorreoIgnoreCase(
                "inexistente@example.com"
            )
            .orElse(null);

        assertNull(usuario);

        AuthenticationOutcome outcome =
            authProvider.evaluarCredenciales(
                new AuthCredentials(
                    "inexistente@example.com",
                    PASSWORD
                ),
                usuario,
                clock.instant()
            );

        comprobarRechazo(
            AuthenticationStatus.USER_NOT_FOUND,
            outcome
        );
    }

    @Test
    @DisplayName("Debe rechazar una cuenta desactivada")
    void debeRechazarCuentaDesactivada() {

        Usuario usuario = crearUsuario();

        usuario.desactivar();

        usuario = persistirYRecuperar(usuario);

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        comprobarRechazo(
            AuthenticationStatus.ACCOUNT_DISABLED,
            outcome
        );

        assertFalse(usuario.isActivo());
    }

    @Test
    @DisplayName("Debe rechazar una cuenta bloqueada")
    void debeRechazarCuentaBloqueada() {

        Usuario usuario = crearUsuario();

        Instant ahora = clock.instant();

        usuario.bloquearHasta(
            ahora.plus(
                15,
                ChronoUnit.MINUTES
            )
        );

        usuario = persistirYRecuperar(usuario);

        AuthenticationOutcome outcome =
            authProvider.evaluarCredenciales(
                crearCredenciales(),
                usuario,
                ahora
            );

        comprobarRechazo(
            AuthenticationStatus.ACCOUNT_LOCKED,
            outcome
        );

        assertTrue(
            usuario.estaBloqueado(ahora)
        );
    }

    @Test
    @DisplayName("Debe aceptar credenciales con bloqueo expirado")
    void debeAceptarBloqueoExpirado() {

        Usuario usuario = crearUsuario();

        Instant ahora = clock.instant();

        usuario.bloquearHasta(
            ahora.minusSeconds(60)
        );

        usuario = persistirYRecuperar(usuario);

        AuthenticationOutcome outcome =
            authProvider.evaluarCredenciales(
                crearCredenciales(),
                usuario,
                ahora
            );

        assertTrue(outcome.isSuccess());
    }

    @Test
    @DisplayName("Debe evaluar correctamente un correo normalizado")
    void debeEvaluarCorreoNormalizado() {

        Usuario usuario = crearUsuario();

        AuthCredentials credentials =
            new AuthCredentials(
                "  USUARIO@EXAMPLE.COM  ",
                PASSWORD
            );

        AuthenticationOutcome outcome =
            authProvider.evaluarCredenciales(
                credentials,
                usuario,
                clock.instant()
            );

        assertTrue(outcome.isSuccess());

        assertEquals(
            CORREO,
            outcome.getResult()
                .orElseThrow()
                .correo()
        );
    }

    @Test
    @DisplayName("Debe recuperar los roles persistidos")
    void debeRecuperarRolesPersistidos() {

        Usuario usuario = crearUsuario();

        usuario.asignarRol(Rol.SECRETARIO);
        usuario.asignarRol(Rol.ADMIN);

        usuario = persistirYRecuperar(usuario);

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        AuthResult resultado =
            outcome.getResult().orElseThrow();

        assertEquals(
            Set.of(
                Rol.ESTUDIANTE,
                Rol.SECRETARIO,
                Rol.ADMIN
            ),
            resultado.roles()
        );
    }

    @Test
    @DisplayName("Debe conservar el cambio obligatorio de contrasena")
    void debeConservarCambioObligatorio() {

        Usuario usuario = crearUsuario();

        usuario.exigirCambioPassword();

        usuario = persistirYRecuperar(usuario);

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        assertTrue(outcome.isSuccess());

        assertTrue(
            outcome.getResult()
                .orElseThrow()
                .debeCambiarPassword()
        );
    }

    @Test
    @DisplayName("Debe verificar hashes reales con costes anteriores")
    void debeVerificarHashConCosteAnterior() {

        Usuario usuario = crearUsuario();

        PasswordEncoder encoderAnterior =
            new BCryptPasswordEncoder(10);

        String hashAnterior =
            encoderAnterior.encode(PASSWORD);

        usuario.cambiarPasswordHash(hashAnterior);

        usuario = persistirYRecuperar(usuario);

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        assertTrue(outcome.isSuccess());

        assertFalse(
            outcome.getResult()
                .orElseThrow()
                .debeCambiarPassword()
        );

        assertTrue(
            hashAnterior.equals(
                usuario.getPasswordHash()
            ),
            "El proveedor no debe modificar el hash"
        );
    }

    @Test
    @DisplayName("No debe modificar el estado persistente durante una evaluacion exitosa")
    void noDebeModificarEstadoEnEvaluacionExitosa() {

        Usuario usuario = crearUsuario();

        usuario.registrarIntentoFallido();
        usuario.registrarIntentoFallido();

        usuario.bloquearHasta(
            clock.instant().minusSeconds(60)
        );

        usuario = persistirYRecuperar(usuario);

        var usuarioId = usuario.getId();

        Instant bloqueoOriginal =
            usuario.getBloqueadoHasta();

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        assertTrue(outcome.isSuccess());

        entityManager.flush();
        entityManager.clear();

        Usuario usuarioPersistido =
            usuarioRepository.findById(usuarioId)
                .orElseThrow();

        assertAll(
            () -> assertEquals(
                2,
                usuarioPersistido.getIntentosFallidos()
            ),
            () -> assertEquals(
                bloqueoOriginal,
                usuarioPersistido.getBloqueadoHasta()
            ),
            () -> assertNull(
                usuarioPersistido.getUltimoAcceso()
            ),
            () -> assertTrue(
                usuarioPersistido.isActivo()
            )
        );
    }

    @Test
    @DisplayName("No debe persistir incrementos ante contrasenas incorrectas")
    void noDebePersistirIncrementosFallidos() {

        Usuario usuario = crearUsuario();

        usuario.registrarIntentoFallido();

        usuario = persistirYRecuperar(usuario);

        var usuarioId = usuario.getId();

        AuthenticationOutcome outcome =
            authProvider.evaluarCredenciales(
                new AuthCredentials(
                    CORREO,
                    PASSWORD_INCORRECTO
                ),
                usuario,
                clock.instant()
            );

        comprobarRechazo(
            AuthenticationStatus.INVALID_CREDENTIALS,
            outcome
        );

        entityManager.flush();
        entityManager.clear();

        Usuario usuarioPersistido =
            usuarioRepository.findById(usuarioId)
                .orElseThrow();

        assertAll(
            () -> assertEquals(
                1,
                usuarioPersistido.getIntentosFallidos()
            ),
            () -> assertNull(
                usuarioPersistido.getBloqueadoHasta()
            ),
            () -> assertNull(
                usuarioPersistido.getUltimoAcceso()
            )
        );
    }

    // Metodos auxiliares

    private Usuario crearUsuario() {

        Usuario usuario = new Usuario(
            CEDULA,
            "Usuario",
            "Integracion",
            CORREO,
            passwordEncoder.encode(PASSWORD),
            clock.instant()
        );

        usuario.asignarRol(Rol.ESTUDIANTE);

        return persistirYRecuperar(usuario);
    }

    private Usuario persistirYRecuperar(
        Usuario usuario
    ) {

        Usuario usuarioGuardado =
            usuarioRepository.saveAndFlush(usuario);

        var usuarioId = usuarioGuardado.getId();

        entityManager.clear();

        return usuarioRepository
            .findByIdWithRoles(usuarioId)
            .orElseThrow();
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
            clock.instant()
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
