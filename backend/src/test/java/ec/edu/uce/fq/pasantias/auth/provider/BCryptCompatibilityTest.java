
package ec.edu.uce.fq.pasantias.auth.provider;

import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationOutcome;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationStatus;
import ec.edu.uce.fq.pasantias.auth.policy.PasswordPolicy;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.Rol;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.EnumSource;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder.BCryptVersion;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class BCryptCompatibilityTest {

    private static final String CORREO =
        "usuario@example.com";

    private static final String PASSWORD =
        "Password-de-prueba-2026";

    private static final Instant AHORA =
        Instant.parse("2026-11-29T12:00:00Z");

    private static BCryptPasswordEncoder passwordEncoder;

    private static LocalAuthProvider authProvider;

    @BeforeAll
    static void configurarProveedor() {

        passwordEncoder =
            new BCryptPasswordEncoder(12);

        authProvider = new LocalAuthProvider(
            passwordEncoder,
            new PasswordPolicy()
        );
    }

    // Compatibilidad con el codificador real

    @Test
    @DisplayName("Debe autenticar con un hash BCrypt real")
    void debeAutenticarConHashReal() {

        String hash =
            passwordEncoder.encode(PASSWORD);

        Usuario usuario = crearUsuario(hash);

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario, PASSWORD);

        assertAll(
            () -> assertEquals(
                60,
                hash.length()
            ),
            () -> assertTrue(
                outcome.isSuccess()
            ),
            () -> assertEquals(
                AuthenticationStatus.SUCCESS,
                outcome.getStatus()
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
    @DisplayName("Debe rechazar una contrasena incorrecta")
    void debeRechazarPasswordIncorrecto() {

        String hash =
            passwordEncoder.encode(PASSWORD);

        AuthenticationOutcome outcome =
            evaluarUsuario(
                crearUsuario(hash),
                "Password-incorrecto-2026"
            );

        comprobarRechazo(
            AuthenticationStatus.INVALID_CREDENTIALS,
            outcome
        );
    }

    // Compatibilidad de variantes BCrypt

    @ParameterizedTest
    @EnumSource(BCryptVersion.class)
    @DisplayName("Debe autenticar con todas las variantes BCrypt soportadas")
    void debeAceptarVariantesBCrypt(
        BCryptVersion version
    ) {

        BCryptPasswordEncoder encoder =
            new BCryptPasswordEncoder(
                version,
                10
            );

        String hash =
            encoder.encode(PASSWORD);

        AuthenticationOutcome outcome =
            evaluarUsuario(
                crearUsuario(hash),
                PASSWORD
            );

        assertTrue(
            outcome.isSuccess()
        );
    }

    // Compatibilidad de costes

    @ParameterizedTest
    @ValueSource(ints = {
        4,
        10,
        12,
        13,
        14
    })
    @DisplayName("Debe autenticar con hashes reales de costes compatibles")
    void debeAceptarCostesCompatibles(
        int coste
    ) {

        BCryptPasswordEncoder encoder =
            new BCryptPasswordEncoder(coste);

        String hash =
            encoder.encode(PASSWORD);

        AuthenticationOutcome outcome =
            evaluarUsuario(
                crearUsuario(hash),
                PASSWORD
            );

        assertTrue(
            outcome.isSuccess()
        );
    }

    // Aleatoriedad del salt

    @Test
    @DisplayName("Debe aceptar hashes diferentes para una misma contrasena")
    void debeAceptarHashesConSaltDiferente() {

        String primerHash =
            passwordEncoder.encode(PASSWORD);

        String segundoHash =
            passwordEncoder.encode(PASSWORD);

        assertTrue(
            !primerHash.equals(segundoHash),
            "Los hashes deben ser diferentes"
        );

        assertAll(
            () -> assertTrue(
                evaluarUsuario(
                    crearUsuario(primerHash),
                    PASSWORD
                ).isSuccess()
            ),
            () -> assertTrue(
                evaluarUsuario(
                    crearUsuario(segundoHash),
                    PASSWORD
                ).isSuccess()
            )
        );
    }

    // Compatibilidad de contrasenas

    @ParameterizedTest
    @ValueSource(strings = {
        "Contrasena-con-espacios internos",
        "  Password-con-espacios  ",
        "Contrase\u00f1a-segura-2026",
        "abc123"
    })
    @DisplayName("Debe verificar contrasenas existentes sin modificarlas")
    void debeAceptarPasswordsCompatibles(
        String password
    ) {

        String hash =
            passwordEncoder.encode(password);

        AuthenticationOutcome outcome =
            evaluarUsuario(
                crearUsuario(hash),
                password
            );

        assertTrue(
            outcome.isSuccess()
        );
    }

    @Test
    @DisplayName("Debe verificar una contrasena ASCII de 72 bytes")
    void debeAceptarLimiteAscii() {

        String password =
            "a".repeat(72);

        String hash =
            passwordEncoder.encode(password);

        assertTrue(
            evaluarUsuario(
                crearUsuario(hash),
                password
            ).isSuccess()
        );
    }

    @Test
    @DisplayName("Debe verificar una contrasena Unicode de 72 bytes")
    void debeAceptarLimiteUnicode() {

        String password =
            "\u00f1".repeat(36);

        String hash =
            passwordEncoder.encode(password);

        assertTrue(
            evaluarUsuario(
                crearUsuario(hash),
                password
            ).isSuccess()
        );
    }

    @Test
    @DisplayName("Debe rechazar contrasenas que superan 72 bytes")
    void debeRechazarExcesoBytes() {

        String hash =
            passwordEncoder.encode(PASSWORD);

        AuthenticationOutcome outcome =
            evaluarUsuario(
                crearUsuario(hash),
                "a".repeat(73)
            );

        comprobarRechazo(
            AuthenticationStatus.INVALID_PASSWORD_FORMAT,
            outcome
        );
    }

    // Validacion estructural

    @Test
    @DisplayName("Debe rechazar un salt no canonico")
    void debeRechazarSaltNoCanonico() {

        String hash =
            passwordEncoder.encode(PASSWORD);

        String hashIncompatible =
            sustituirCaracter(
                hash,
                28,
                'A'
            );

        AuthenticationOutcome outcome =
            evaluarUsuario(
                crearUsuario(hashIncompatible),
                PASSWORD
            );

        comprobarRechazo(
            AuthenticationStatus.INVALID_PASSWORD_HASH,
            outcome
        );
    }

    @Test
    @DisplayName("Debe rechazar un resultado BCrypt no canonico")
    void debeRechazarResultadoNoCanonico() {

        String hash =
            passwordEncoder.encode(PASSWORD);

        String hashIncompatible =
            sustituirCaracter(
                hash,
                59,
                'A'
            );

        AuthenticationOutcome outcome =
            evaluarUsuario(
                crearUsuario(hashIncompatible),
                PASSWORD
            );

        comprobarRechazo(
            AuthenticationStatus.INVALID_PASSWORD_HASH,
            outcome
        );
    }

    @Test
    @DisplayName("Debe conservar el estado del usuario autenticado")
    void debeConservarEstadoUsuario() {

        String hash =
            passwordEncoder.encode(PASSWORD);

        Usuario usuario =
            crearUsuario(hash);

        usuario.registrarIntentoFallido();

        AuthenticationOutcome outcome =
            evaluarUsuario(
                usuario,
                PASSWORD
            );

        assertAll(
            () -> assertTrue(
                outcome.isSuccess()
            ),
            () -> assertEquals(
                1,
                usuario.getIntentosFallidos()
            ),
            () -> assertNull(
                usuario.getUltimoAcceso()
            ),
            () -> assertTrue(
                hash.equals(
                    usuario.getPasswordHash()
                )
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar usuarios inexistentes con el codificador real")
    void debeRechazarUsuarioInexistente() {

        AuthenticationOutcome outcome =
            evaluarUsuario(
                null,
                PASSWORD
            );

        comprobarRechazo(
            AuthenticationStatus.USER_NOT_FOUND,
            outcome
        );
    }

    // Metodos auxiliares

    private Usuario crearUsuario(
        String hash
    ) {

        Usuario usuario = new Usuario(
            "0000000001",
            "Usuario",
            "Prueba",
            CORREO,
            hash,
            AHORA
        );

        usuario.asignarRol(
            Rol.ESTUDIANTE
        );

        return usuario;
    }

    private AuthenticationOutcome evaluarUsuario(
        Usuario usuario,
        String password
    ) {

        return authProvider.evaluarCredenciales(
            new AuthCredentials(
                CORREO,
                password
            ),
            usuario,
            AHORA
        );
    }

    private String sustituirCaracter(
        String valor,
        int indice,
        char caracter
    ) {

        StringBuilder resultado =
            new StringBuilder(valor);

        resultado.setCharAt(
            indice,
            caracter
        );

        return resultado.toString();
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
