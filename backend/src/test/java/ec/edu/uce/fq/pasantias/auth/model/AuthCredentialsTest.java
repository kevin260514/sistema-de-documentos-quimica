
package ec.edu.uce.fq.pasantias.auth.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuthCredentialsTest {

    private static final String CORREO =
        "usuario@example.com";

    private static final String PASSWORD =
        "Password-de-prueba";

    @Test
    @DisplayName("Debe crear credenciales validas")
    void debeCrearCredencialesValidas() {

        AuthCredentials credentials =
            new AuthCredentials(CORREO, PASSWORD);

        assertAll(
            () -> assertEquals(
                CORREO,
                credentials.getCorreo()
            ),
            () -> assertEquals(
                PASSWORD,
                credentials.getPassword()
            )
        );
    }

    @Test
    @DisplayName("Debe normalizar las mayusculas del correo")
    void debeNormalizarCorreo() {

        AuthCredentials credentials = new AuthCredentials(
            "USUARIO@EXAMPLE.COM",
            PASSWORD
        );

        assertEquals(
            CORREO,
            credentials.getCorreo()
        );
    }

    @Test
    @DisplayName("Debe eliminar espacios externos del correo")
    void debeEliminarEspaciosCorreo() {

        AuthCredentials credentials = new AuthCredentials(
            "  usuario@example.com  ",
            PASSWORD
        );

        assertEquals(
            CORREO,
            credentials.getCorreo()
        );
    }

    @Test
    @DisplayName("Debe rechazar un correo nulo")
    void debeRechazarCorreoNulo() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new AuthCredentials(null, PASSWORD)
        );
    }

    @Test
    @DisplayName("Debe rechazar un correo vacio")
    void debeRechazarCorreoVacio() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new AuthCredentials("", PASSWORD)
        );
    }

    @Test
    @DisplayName("Debe rechazar un correo compuesto por espacios")
    void debeRechazarCorreoEnBlanco() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new AuthCredentials("   ", PASSWORD)
        );
    }

    @Test
    @DisplayName("Debe rechazar un correo superior a 150 caracteres")
    void debeRechazarCorreoDemasiadoLargo() {

        String correoLargo =
            "a".repeat(151);

        assertThrows(
            IllegalArgumentException.class,
            () -> new AuthCredentials(
                correoLargo,
                PASSWORD
            )
        );
    }

    @Test
    @DisplayName("Debe aceptar un correo de exactamente 150 caracteres")
    void debeAceptarLongitudMaximaCorreo() {

        String correoLimite =
            "a".repeat(138) + "@example.com";

        AuthCredentials credentials =
            new AuthCredentials(
                correoLimite,
                PASSWORD
            );

        assertEquals(
            150,
            credentials.getCorreo().length()
        );
    }

    @Test
    @DisplayName("Debe rechazar una contrasena nula")
    void debeRechazarPasswordNulo() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new AuthCredentials(CORREO, null)
        );
    }

    @Test
    @DisplayName("Debe rechazar una contrasena vacia")
    void debeRechazarPasswordVacio() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new AuthCredentials(CORREO, "")
        );
    }

    @Test
    @DisplayName("Debe conservar exactamente la contrasena recibida")
    void debeConservarPasswordOriginal() {

        String passwordOriginal =
            "  Password-De-Prueba  ";

        AuthCredentials credentials =
            new AuthCredentials(
                CORREO,
                passwordOriginal
            );

        assertEquals(
            passwordOriginal,
            credentials.getPassword()
        );
    }

    @Test
    @DisplayName("No debe exponer credenciales mediante toString")
    void noDebeExponerCredenciales() {

        AuthCredentials credentials =
            new AuthCredentials(CORREO, PASSWORD);

        String representacion =
            credentials.toString();

        assertAll(
            () -> assertFalse(
                representacion.contains(PASSWORD)
            ),
            () -> assertFalse(
                representacion.contains(CORREO)
            ),
            () -> assertEquals(
                "AuthCredentials[REDACTED]",
                representacion
            )
        );
    }
}
