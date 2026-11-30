
package ec.edu.uce.fq.pasantias.auth.refresh;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

class RefreshTokenHasherTest {

    private RefreshTokenHasher hasher;

    private RefreshTokenGenerator generator;

    @BeforeEach
    void prepararPrueba() {

        hasher = new RefreshTokenHasher();

        generator = new RefreshTokenGenerator();
    }

    @Test
    @DisplayName("Debe aceptar un token generado correctamente")
    void debeAceptarTokenValido() {

        assertTrue(
            hasher.esFormatoValido(
                generator.generarToken()
            )
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
        " ",
        "   ",
        "\n",
        "\t",
        "token-invalido",
        "123456789",
        "Bearer token"
    })
    @DisplayName("Debe rechazar tokens nulos, vacios o invalidos")
    void debeRechazarTokensInvalidos(
        String token
    ) {

        assertFalse(
            hasher.esFormatoValido(token)
        );
    }

    @Test
    @DisplayName("Debe rechazar tokens de 42 caracteres")
    void debeRechazarTokensCortos() {

        assertFalse(
            hasher.esFormatoValido(
                "A".repeat(42)
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar tokens de 44 caracteres")
    void debeRechazarTokensLargos() {

        assertFalse(
            hasher.esFormatoValido(
                "A".repeat(44)
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "+",
        "/",
        "=",
        " ",
        "\n",
        "\r",
        "\t",
        ".",
        "%",
        ":",
        ";",
        "ñ"
    })
    @DisplayName("Debe rechazar caracteres no permitidos")
    void debeRechazarCaracteresInvalidos(
        String caracter
    ) {

        String token =
            "A".repeat(42) + caracter;

        assertFalse(
            hasher.esFormatoValido(token)
        );
    }

    @Test
    @DisplayName("Debe rechazar padding adicional")
    void debeRechazarPadding() {

        String token =
            generator.generarToken() + "=";

        assertFalse(
            hasher.esFormatoValido(token)
        );
    }

    @Test
    @DisplayName("Debe rechazar espacios iniciales y finales")
    void debeRechazarEspacios() {

        String token =
            generator.generarToken();

        assertAll(
            () -> assertFalse(
                hasher.esFormatoValido(" " + token)
            ),
            () -> assertFalse(
                hasher.esFormatoValido(token + " ")
            )
        );
    }

    @Test
    @DisplayName("Debe aceptar una representacion canonica de 32 bytes")
    void debeAceptarRepresentacionCanonica() {

        String token =
            Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(new byte[32]);

        assertTrue(
            hasher.esFormatoValido(token)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "B",
        "C",
        "D"
    })
    @DisplayName("Debe rechazar representaciones Base64 no canonicas")
    void debeRechazarRepresentacionesNoCanonicas(
        String ultimoCaracter
    ) {

        String token =
            "A".repeat(42) + ultimoCaracter;

        assertFalse(
            hasher.esFormatoValido(token)
        );
    }

    @Test
    @DisplayName("Debe producir un hash hexadecimal de 64 caracteres")
    void debeProducirHashSha256() {

        String hash =
            hasher.calcularHash(
                generator.generarToken()
            );

        assertAll(
            () -> assertNotNull(hash),
            () -> assertEquals(
                64,
                hash.length()
            ),
            () -> assertTrue(
                hash.matches("[a-f0-9]{64}")
            )
        );
    }

    @Test
    @DisplayName("Debe calcular SHA-256 sobre la representacion ASCII del token")
    void debeCalcularHashCorrectamente()
            throws Exception {

        String token =
            "A".repeat(43);

        byte[] hashEsperado =
            MessageDigest.getInstance("SHA-256")
                .digest(
                    token.getBytes(
                        StandardCharsets.US_ASCII
                    )
                );

        String esperado =
            HexFormat.of()
                .formatHex(hashEsperado);

        assertEquals(
            esperado,
            hasher.calcularHash(token)
        );
    }

    @Test
    @DisplayName("El mismo token debe producir el mismo hash")
    void debeSerDeterminista() {

        String token =
            generator.generarToken();

        assertEquals(
            hasher.calcularHash(token),
            hasher.calcularHash(token)
        );
    }

    @Test
    @DisplayName("Tokens diferentes deben producir hashes diferentes")
    void debeGenerarHashesDiferentes() {

        String primero =
            "A".repeat(43);

        String segundo =
            "B" + "A".repeat(42);

        assertNotEquals(
            hasher.calcularHash(primero),
            hasher.calcularHash(segundo)
        );
    }

    @Test
    @DisplayName("El hash no debe ser igual al token original")
    void hashNoDebeSerIgualAlToken() {

        String token =
            generator.generarToken();

        assertNotEquals(
            token,
            hasher.calcularHash(token)
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
        " ",
        "token-invalido",
        "ABC123",
        "Bearer token"
    })
    @DisplayName("Debe impedir calcular hashes de tokens invalidos")
    void debeImpedirHashDeTokenInvalido(
        String token
    ) {

        assertThrows(
            IllegalArgumentException.class,
            () -> hasher.calcularHash(token)
        );
    }

    @Test
    @DisplayName("Debe impedir calcular hashes de tokens no canonicos")
    void debeImpedirHashNoCanonico() {

        String token =
            "A".repeat(42) + "B";

        assertThrows(
            IllegalArgumentException.class,
            () -> hasher.calcularHash(token)
        );
    }

    @Test
    @DisplayName("Instancias diferentes deben producir el mismo hash")
    void debeMantenerCompatibilidadEntreInstancias() {

        RefreshTokenHasher segundoHasher =
            new RefreshTokenHasher();

        String token =
            generator.generarToken();

        assertEquals(
            hasher.calcularHash(token),
            segundoHasher.calcularHash(token)
        );
    }
}
