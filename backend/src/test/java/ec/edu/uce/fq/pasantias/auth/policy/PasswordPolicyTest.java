package ec.edu.uce.fq.pasantias.auth.policy;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidPasswordException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordPolicyTest {

    private PasswordPolicy passwordPolicy;

    @BeforeEach
    void configurarPolitica() {
        passwordPolicy = new PasswordPolicy();
    }

    // Validaciones de contrasenas nuevas

    @Test
    @DisplayName("Debe aceptar una contrasena nueva valida")
    void debeAceptarPasswordValido() {

        assertDoesNotThrow(
            () -> passwordPolicy.validarNuevaPassword(
                "Password-de-prueba-2026"
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una contrasena de 14 caracteres")
    void debeRechazarLongitudInferiorAlMinimo() {

        assertThrows(
            InvalidPasswordException.class,
            () -> passwordPolicy.validarNuevaPassword(
                "a".repeat(14)
            )
        );
    }

    @Test
    @DisplayName("Debe aceptar exactamente 15 caracteres")
    void debeAceptarLongitudMinima() {

        assertDoesNotThrow(
            () -> passwordPolicy.validarNuevaPassword(
                "a".repeat(15)
            )
        );
    }

    @Test
    @DisplayName("Debe aceptar contrasenas sin mayusculas ni numeros")
    void debeAceptarPasswordSinComposicionObligatoria() {

        assertDoesNotThrow(
            () -> passwordPolicy.validarNuevaPassword(
                "frase de prueba valida"
            )
        );
    }

    @Test
    @DisplayName("Debe permitir espacios al inicio y al final")
    void debePermitirEspaciosExternos() {

        assertDoesNotThrow(
            () -> passwordPolicy.validarNuevaPassword(
                "  frase de prueba  "
            )
        );
    }

    @Test
    @DisplayName("Debe permitir caracteres Unicode validos")
    void debePermitirUnicode() {

        assertDoesNotThrow(
            () -> passwordPolicy.validarNuevaPassword(
                "\u00f1".repeat(15)
            )
        );
    }

    @Test
    @DisplayName("Debe contar puntos de codigo Unicode")
    void debeContarPuntosDeCodigo() {

        String emoji = "\uD83D\uDE00";

        assertThrows(
            InvalidPasswordException.class,
            () -> passwordPolicy.validarNuevaPassword(
                emoji.repeat(14)
            )
        );
    }

    @Test
    @DisplayName("Debe aceptar 15 caracteres Unicode suplementarios")
    void debeAceptarUnicodeSuplementario() {

        String emoji = "\uD83D\uDE00";

        assertDoesNotThrow(
            () -> passwordPolicy.validarNuevaPassword(
                emoji.repeat(15)
            )
        );
    }

    // Validaciones tecnicas de BCrypt

    @Test
    @DisplayName("Debe rechazar una contrasena nula")
    void debeRechazarPasswordNulo() {

        assertThrows(
            InvalidPasswordException.class,
            () -> passwordPolicy.validarLimitesTecnicos(
                null
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una contrasena vacia")
    void debeRechazarPasswordVacio() {

        assertThrows(
            InvalidPasswordException.class,
            () -> passwordPolicy.validarLimitesTecnicos(
                ""
            )
        );
    }

    @Test
    @DisplayName("Debe aceptar exactamente 72 bytes ASCII")
    void debeAceptarMaximoBytesAscii() {

        assertDoesNotThrow(
            () -> passwordPolicy.validarLimitesTecnicos(
                "a".repeat(72)
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar 73 bytes ASCII")
    void debeRechazarExcesoBytesAscii() {

        assertThrows(
            InvalidPasswordException.class,
            () -> passwordPolicy.validarLimitesTecnicos(
                "a".repeat(73)
            )
        );
    }

    @Test
    @DisplayName("Debe aceptar 36 caracteres Unicode de dos bytes")
    void debeAceptarUnicodeDosBytes() {

        assertDoesNotThrow(
            () -> passwordPolicy.validarLimitesTecnicos(
                "\u00f1".repeat(36)
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar 37 caracteres Unicode de dos bytes")
    void debeRechazarExcesoUnicodeDosBytes() {

        assertThrows(
            InvalidPasswordException.class,
            () -> passwordPolicy.validarLimitesTecnicos(
                "\u00f1".repeat(37)
            )
        );
    }

    @Test
    @DisplayName("Debe aceptar 24 caracteres Unicode de tres bytes")
    void debeAceptarUnicodeTresBytes() {

        assertDoesNotThrow(
            () -> passwordPolicy.validarLimitesTecnicos(
                "\u20AC".repeat(24)
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar 25 caracteres Unicode de tres bytes")
    void debeRechazarExcesoUnicodeTresBytes() {

        assertThrows(
            InvalidPasswordException.class,
            () -> passwordPolicy.validarLimitesTecnicos(
                "\u20AC".repeat(25)
            )
        );
    }

    @Test
    @DisplayName("Debe aceptar 18 caracteres Unicode de cuatro bytes")
    void debeAceptarUnicodeCuatroBytes() {

        String emoji = "\uD83D\uDE00";

        assertDoesNotThrow(
            () -> passwordPolicy.validarLimitesTecnicos(
                emoji.repeat(18)
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar 19 caracteres Unicode de cuatro bytes")
    void debeRechazarExcesoUnicodeCuatroBytes() {

        String emoji = "\uD83D\uDE00";

        assertThrows(
            InvalidPasswordException.class,
            () -> passwordPolicy.validarLimitesTecnicos(
                emoji.repeat(19)
            )
        );
    }

    @Test
    @DisplayName("Debe aceptar caracteres mixtos con exactamente 72 bytes")
    void debeAceptarCombinacionDeCaracteres() {

        String password =
            "a".repeat(70) + "\u00f1";

        assertDoesNotThrow(
            () -> passwordPolicy.validarLimitesTecnicos(
                password
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar caracteres mixtos superiores a 72 bytes")
    void debeRechazarCombinacionExcesiva() {

        String password =
            "a".repeat(71) + "\u00f1";

        assertThrows(
            InvalidPasswordException.class,
            () -> passwordPolicy.validarLimitesTecnicos(
                password
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar secuencias Unicode invalidas")
    void debeRechazarUnicodeInvalido() {

        String unicodeInvalido = "\uD800";

        assertThrows(
            InvalidPasswordException.class,
            () -> passwordPolicy.validarLimitesTecnicos(
                unicodeInvalido
            )
        );
    }

    // Compatibilidad con contrasenas existentes

    @Test
    @DisplayName("Debe permitir verificar contrasenas existentes cortas")
    void debePermitirPasswordExistenteCorto() {

        assertDoesNotThrow(
            () -> passwordPolicy.validarLimitesTecnicos(
                "abc123"
            )
        );
    }

    @Test
    @DisplayName("Debe diferenciar contrasenas nuevas de existentes")
    void debeDiferenciarPoliticas() {

        String password = "abc123";

        assertAll(
            () -> assertDoesNotThrow(
                () -> passwordPolicy.validarLimitesTecnicos(
                    password
                )
            ),
            () -> assertThrows(
                InvalidPasswordException.class,
                () -> passwordPolicy.validarNuevaPassword(
                    password
                )
            )
        );
    }

    @Test
    @DisplayName("Debe aplicar el limite de BCrypt a contrasenas nuevas")
    void debeAplicarLimiteTecnicoPasswordNuevo() {

        assertThrows(
            InvalidPasswordException.class,
            () -> passwordPolicy.validarNuevaPassword(
                "a".repeat(73)
            )
        );
    }

    @Test
    @DisplayName("No debe exponer la contrasena en el mensaje de error")
    void noDebeExponerPasswordEnExcepcion() {

        String password = "secreto123";

        InvalidPasswordException exception =
            assertThrows(
                InvalidPasswordException.class,
                () -> passwordPolicy.validarNuevaPassword(
                    password
                )
            );

        assertFalse(
            exception.getMessage().contains(password)
        );
    }


    @Test
    void debeRechazarContrasenasComunes() {

        for (String password : java.util.List.of(
            "password12345678",
            "123456789012345",
            "1234567890123456",
            "qwertyuiopasdfgh",
            "administrator123",
            "contrasena123456"
        )) {

            assertThrows(
                InvalidPasswordException.class,
                () -> passwordPolicy.validarNuevaPassword(password)
            );
        }
    }

    @Test
    void debeRechazarPasswordComunSinDistinguirMayusculas() {

        assertThrows(
            InvalidPasswordException.class,
            () -> passwordPolicy.validarNuevaPassword(
                "PASSWORD12345678"
            )
        );
    }

    @Test
    void debeValidarLimitesTecnicosSinExcepciones() {

        assertAll(
            () -> assertTrue(
                passwordPolicy.cumpleLimitesTecnicos("abc123")
            ),
            () -> assertFalse(
                passwordPolicy.cumpleLimitesTecnicos(null)
            ),
            () -> assertFalse(
                passwordPolicy.cumpleLimitesTecnicos("")
            ),
            () -> assertFalse(
                passwordPolicy.cumpleLimitesTecnicos("a".repeat(73))
            ),
            () -> assertFalse(
                passwordPolicy.cumpleLimitesTecnicos("\uD800")
            )
        );
    }

    @Test
    void debePermitirVerificarPasswordComunExistente() {

        assertTrue(
            passwordPolicy.cumpleLimitesTecnicos(
                "password12345678"
            )
        );
    }
}
