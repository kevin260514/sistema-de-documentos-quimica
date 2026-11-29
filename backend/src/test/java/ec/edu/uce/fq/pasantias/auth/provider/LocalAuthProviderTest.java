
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
import java.util.Locale;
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

    private AuthProvider authProvider;

    @BeforeEach
    void configurarProveedor() {

        when(passwordEncoder.encode(anyString()))
            .thenReturn(DUMMY_HASH);

        authProvider = new LocalAuthProvider(
            passwordEncoder,
            new PasswordPolicy()
        );
    }

    // Contrato del proveedor

    @Test
    @DisplayName("Debe identificar el proveedor como LOCAL")
    void debeIdentificarProveedorLocal() {

        assertEquals(
            AuthOrigen.LOCAL,
            authProvider.getOrigen()
        );
    }

    @Test
    @DisplayName("Debe implementar el contrato AuthProvider")
    void debeImplementarContratoAuthProvider() {

        assertInstanceOf(
            AuthProvider.class,
            authProvider
        );
    }

    @Test
    @DisplayName("Debe generar el hash ficticio una sola vez")
    void debeGenerarHashFicticioUnaVez() {

        authProvider.evaluarCredenciales(
            crearCredenciales(),
            null,
            AHORA
        );

        authProvider.evaluarCredenciales(
            crearCredenciales(),
            null,
            AHORA
        );

        verify(passwordEncoder, times(1))
            .encode(anyString());

        verify(passwordEncoder, times(2))
            .matches(PASSWORD, DUMMY_HASH);
    }

    @Test
    @DisplayName("Debe rechazar un PasswordEncoder nulo")
    void debeRechazarPasswordEncoderNulo() {

        assertThrows(
            NullPointerException.class,
            () -> new LocalAuthProvider(
                null,
                new PasswordPolicy()
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una PasswordPolicy nula")
    void debeRechazarPasswordPolicyNula() {

        assertThrows(
            NullPointerException.class,
            () -> new LocalAuthProvider(
                passwordEncoder,
                null
            )
        );
    }

    // Validaciones tecnicas

    @Test
    @DisplayName("Debe aceptar credenciales tecnicamente validas")
    void debeAceptarCredencialesValidas() {

        assertTrue(
            authProvider.validarCredenciales(
                crearCredenciales()
            )
        );

        verify(passwordEncoder, never())
            .matches(anyString(), anyString());
    }

    @Test
    @DisplayName("Debe rechazar credenciales nulas")
    void debeRechazarCredencialesNulas() {

        assertThrows(
            NullPointerException.class,
            () -> authProvider.validarCredenciales(null)
        );
    }

    @Test
    @DisplayName("Debe aceptar exactamente 72 bytes ASCII")
    void debeAceptarLimiteAscii() {

        AuthCredentials credentials =
            new AuthCredentials(
                CORREO,
                "a".repeat(72)
            );

        assertTrue(
            authProvider.validarCredenciales(credentials)
        );
    }

    @Test
    @DisplayName("Debe rechazar 73 bytes ASCII")
    void debeRechazarExcesoAscii() {

        AuthCredentials credentials =
            new AuthCredentials(
                CORREO,
                "a".repeat(73)
            );

        assertFalse(
            authProvider.validarCredenciales(credentials)
        );
    }

    @Test
    @DisplayName("Debe aceptar exactamente 72 bytes Unicode")
    void debeAceptarLimiteUnicode() {

        AuthCredentials credentials =
            new AuthCredentials(
                CORREO,
                "\u00f1".repeat(36)
            );

        assertTrue(
            authProvider.validarCredenciales(credentials)
        );
    }

    @Test
    @DisplayName("Debe rechazar Unicode superior a 72 bytes")
    void debeRechazarExcesoUnicode() {

        AuthCredentials credentials =
            new AuthCredentials(
                CORREO,
                "\u00f1".repeat(37)
            );

        assertFalse(
            authProvider.validarCredenciales(credentials)
        );
    }

    @Test
    @DisplayName("Debe rechazar secuencias Unicode invalidas")
    void debeRechazarUnicodeInvalido() {

        AuthCredentials credentials =
            new AuthCredentials(
                CORREO,
                "\uD800"
            );

        assertFalse(
            authProvider.validarCredenciales(credentials)
        );
    }

    @Test
    @DisplayName("Debe aceptar contrasenas existentes cortas")
    void debeAceptarPasswordExistenteCorto() {

        String passwordAnterior = "abc123";

        Usuario usuario = crearUsuario();

        when(passwordEncoder.matches(
            passwordAnterior,
            PASSWORD_HASH
        )).thenReturn(true);

        AuthenticationOutcome outcome =
            authProvider.evaluarCredenciales(
                new AuthCredentials(
                    CORREO,
                    passwordAnterior
                ),
                usuario,
                AHORA
            );

        assertTrue(outcome.isSuccess());

        verify(passwordEncoder)
            .matches(
                passwordAnterior,
                PASSWORD_HASH
            );
    }

    @Test
    @DisplayName("No debe modificar espacios de la contrasena")
    void noDebeModificarPassword() {

        String passwordConEspacios =
            "  Password-de-prueba  ";

        Usuario usuario = crearUsuario();

        when(passwordEncoder.matches(
            passwordConEspacios,
            PASSWORD_HASH
        )).thenReturn(true);

        AuthenticationOutcome outcome =
            authProvider.evaluarCredenciales(
                new AuthCredentials(
                    CORREO,
                    passwordConEspacios
                ),
                usuario,
                AHORA
            );

        assertTrue(outcome.isSuccess());

        verify(passwordEncoder)
            .matches(
                passwordConEspacios,
                PASSWORD_HASH
            );
    }

    // Identidad y resultado

    @Test
    @DisplayName("Debe evaluar correctamente el correo normalizado")
    void debeEvaluarCorreoNormalizado() {

        Usuario usuario = crearUsuario();

        simularPasswordCorrecto();

        AuthenticationOutcome outcome =
            authProvider.evaluarCredenciales(
                new AuthCredentials(
                    "  USUARIO@EXAMPLE.COM  ",
                    PASSWORD
                ),
                usuario,
                AHORA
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
    @DisplayName("Debe conservar los roles asignados")
    void debeConservarRoles() {

        Usuario usuario = crearUsuario();

        usuario.asignarRol(Rol.SECRETARIO);
        usuario.asignarRol(Rol.ADMIN);

        simularPasswordCorrecto();

        AuthResult resultado =
            evaluarUsuario(usuario)
                .getResult()
                .orElseThrow();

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

        simularPasswordCorrecto();

        AuthResult resultado =
            evaluarUsuario(usuario)
                .getResult()
                .orElseThrow();

        assertTrue(
            resultado.debeCambiarPassword()
        );
    }

    @Test
    @DisplayName("Debe conservar el estado de contrasena actualizada")
    void debeConservarPasswordActualizado() {

        Usuario usuario = crearUsuario();

        usuario.cambiarPasswordHash(PASSWORD_HASH);

        simularPasswordCorrecto();

        AuthResult resultado =
            evaluarUsuario(usuario)
                .getResult()
                .orElseThrow();

        assertFalse(
            resultado.debeCambiarPassword()
        );
    }

    // Compatibilidad y gestion de errores

    @Test
    @DisplayName("Debe aceptar hashes existentes con coste anterior")
    void debeAceptarHashConCosteAnterior() {

        Usuario usuario = crearUsuario();

        String hashAnterior =
            construirHashCanonico(10);

        usuario.cambiarPasswordHash(hashAnterior);

        when(passwordEncoder.matches(
            PASSWORD,
            hashAnterior
        )).thenReturn(true);

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        assertTrue(outcome.isSuccess());

        verify(passwordEncoder)
            .matches(PASSWORD, hashAnterior);
    }

    @Test
    @DisplayName("Debe rechazar versiones BCrypt incompatibles")
    void debeRechazarVersionIncompatible() {

        String hashIncompatible =
            "$2x$" + PASSWORD_HASH.substring(4);

        comprobarHashIncompatible(
            hashIncompatible
        );
    }

    @Test
    @DisplayName("Debe rechazar hashes con longitud incorrecta")
    void debeRechazarLongitudHashIncorrecta() {

        String hashIncompatible =
            PASSWORD_HASH.substring(0, 59);

        comprobarHashIncompatible(
            hashIncompatible
        );
    }

    @Test
    @DisplayName("Debe rechazar caracteres incompatibles en el hash")
    void debeRechazarCaracteresHashInvalidos() {

        String hashIncompatible =
            PASSWORD_HASH.substring(0, 59) + "!";

        comprobarHashIncompatible(
            hashIncompatible
        );
    }

    @Test
    @DisplayName("Debe propagar errores inesperados del codificador")
    void debePropagarErrorCodificador() {

        Usuario usuario = crearUsuario();

        IllegalStateException error =
            new IllegalStateException(
                "Error interno de prueba"
            );

        when(passwordEncoder.matches(
            PASSWORD,
            PASSWORD_HASH
        )).thenThrow(error);

        IllegalStateException resultado =
            assertThrows(
                IllegalStateException.class,
                () -> evaluarUsuario(usuario)
            );

        assertSame(error, resultado);

        assertEquals(
            0,
            usuario.getIntentosFallidos()
        );
    }

    @Test
    @DisplayName("No debe modificar el hash almacenado")
    void noDebeModificarPasswordHash() {

        Usuario usuario = crearUsuario();

        simularPasswordCorrecto();

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        assertTrue(outcome.isSuccess());

        assertTrue(
            PASSWORD_HASH.equals(
                usuario.getPasswordHash()
            ),
            "El hash almacenado fue modificado"
        );

        verify(passwordEncoder, times(1))
            .encode(anyString());
    }

    // Validacion estructural canonica de BCrypt

    @ParameterizedTest
    @ValueSource(strings = {
        "2a",
        "2b",
        "2y"
    })
    @DisplayName("Debe aceptar las variantes BCrypt compatibles")
    void debeAceptarVariantesCompatibles(
        String version
    ) {

        String hash =
            "$" + version + "$"
                + PASSWORD_HASH.substring(4);

        comprobarHashCompatible(hash);
    }

    @ParameterizedTest
    @ValueSource(chars = {
        '.',
        'O',
        'e',
        'u'
    })
    @DisplayName("Debe admitir las terminaciones canonicas del salt")
    void debeAceptarSaltCanonico(
        char terminacion
    ) {

        String hash =
            sustituirCaracter(
                PASSWORD_HASH,
                28,
                terminacion
            );

        comprobarHashCompatible(hash);
    }

    @ParameterizedTest
    @ValueSource(chars = {
        'A',
        'B',
        '/',
        '0',
        '9'
    })
    @DisplayName("Debe rechazar terminaciones no canonicas del salt")
    void debeRechazarSaltNoCanonico(
        char terminacion
    ) {

        String hash =
            sustituirCaracter(
                PASSWORD_HASH,
                28,
                terminacion
            );

        comprobarHashIncompatible(hash);
    }

    @ParameterizedTest
    @ValueSource(chars = {
        '.',
        'C',
        'G',
        'K',
        'O',
        'S',
        'W',
        'a',
        'e',
        'i',
        'm',
        'q',
        'u',
        'y',
        '2',
        '6'
    })
    @DisplayName("Debe aceptar terminaciones canonicas del resultado BCrypt")
    void debeAceptarResultadoCanonico(
        char terminacion
    ) {

        String hash =
            sustituirCaracter(
                PASSWORD_HASH,
                59,
                terminacion
            );

        comprobarHashCompatible(hash);
    }

    @ParameterizedTest
    @ValueSource(chars = {
        'A',
        'B',
        '/',
        '0',
        '9'
    })
    @DisplayName("Debe rechazar terminaciones no canonicas del resultado BCrypt")
    void debeRechazarResultadoNoCanonico(
        char terminacion
    ) {

        String hash =
            sustituirCaracter(
                PASSWORD_HASH,
                59,
                terminacion
            );

        comprobarHashIncompatible(hash);
    }

    @ParameterizedTest
    @ValueSource(ints = {
        4,
        10,
        12,
        14
    })
    @DisplayName("Debe admitir costes BCrypt compatibles")
    void debeAceptarCostesValidos(
        int coste
    ) {

        comprobarHashCompatible(
            construirHashCanonico(coste)
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {
        0,
        3,
        15,
        16,
        31,
        32,
        99
    })
    @DisplayName("Debe rechazar costes BCrypt incompatibles")
    void debeRechazarCostesInvalidos(
        int coste
    ) {

        comprobarHashIncompatible(
            construirHashCanonico(coste)
        );
    }

    @Test
    @DisplayName("Debe rechazar hashes con espacios adicionales")
    void debeRechazarHashConEspacios() {

        comprobarHashIncompatible(
            PASSWORD_HASH + " "
        );
    }

    @Test
    @DisplayName("Debe rechazar hashes con saltos de linea adicionales")
    void debeRechazarHashConSaltoDeLinea() {

        comprobarHashIncompatible(
            PASSWORD_HASH + "\n"
        );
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

    private void comprobarHashCompatible(
        String hash
    ) {

        Usuario usuario = crearUsuario();

        usuario.cambiarPasswordHash(hash);

        when(passwordEncoder.matches(
            PASSWORD,
            hash
        )).thenReturn(true);

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        assertTrue(outcome.isSuccess());

        verify(passwordEncoder)
            .matches(PASSWORD, hash);

        verify(passwordEncoder, never())
            .matches(PASSWORD, DUMMY_HASH);
    }

    private void comprobarHashIncompatible(
        String hash
    ) {

        Usuario usuario = crearUsuario();

        usuario.cambiarPasswordHash(hash);

        AuthenticationOutcome outcome =
            evaluarUsuario(usuario);

        comprobarRechazo(
            AuthenticationStatus.INVALID_PASSWORD_HASH,
            outcome
        );

        verify(passwordEncoder, never())
            .matches(PASSWORD, hash);

        verify(passwordEncoder)
            .matches(PASSWORD, DUMMY_HASH);

        assertEquals(
            0,
            usuario.getIntentosFallidos()
        );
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
