
package ec.edu.uce.fq.pasantias.auth.refresh;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.RepeatedTest;

import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class RefreshTokenGeneratorTest {

    private RefreshTokenGenerator generator;

    @BeforeEach
    void prepararPrueba() {

        generator = new RefreshTokenGenerator();
    }

    @Test
    @DisplayName("Debe generar un token no nulo")
    void debeGenerarTokenNoNulo() {

        assertNotNull(generator.generarToken());
    }

    @Test
    @DisplayName("Debe generar un token no vacio")
    void debeGenerarTokenNoVacio() {

        assertFalse(
            generator.generarToken().isBlank()
        );
    }

    @RepeatedTest(20)
    @DisplayName("Debe generar tokens de exactamente 43 caracteres")
    void debeGenerarLongitudCorrecta() {

        assertEquals(
            43,
            generator.generarToken().length()
        );
    }

    @RepeatedTest(20)
    @DisplayName("Debe utilizar exclusivamente caracteres Base64 URL safe")
    void debeUtilizarCaracteresPermitidos() {

        String token = generator.generarToken();

        assertTrue(
            token.matches("[A-Za-z0-9_-]{43}")
        );
    }

    @Test
    @DisplayName("No debe incluir caracteres de padding")
    void noDebeIncluirPadding() {

        String token = generator.generarToken();

        assertFalse(token.contains("="));
    }

    @Test
    @DisplayName("No debe incluir caracteres incompatibles con URL")
    void noDebeIncluirCaracteresIncompatibles() {

        String token = generator.generarToken();

        assertAll(
            () -> assertFalse(token.contains("+")),
            () -> assertFalse(token.contains("/")),
            () -> assertFalse(token.contains(" ")),
            () -> assertFalse(token.contains("\n")),
            () -> assertFalse(token.contains("\r")),
            () -> assertFalse(token.contains("\t"))
        );
    }

    @RepeatedTest(20)
    @DisplayName("Debe representar exactamente 32 bytes")
    void debeRepresentar256Bits() {

        String token = generator.generarToken();

        byte[] contenido =
            Base64.getUrlDecoder().decode(token);

        assertEquals(
            32,
            contenido.length
        );
    }

    @RepeatedTest(20)
    @DisplayName("Debe utilizar una representacion Base64 canonica")
    void debeGenerarRepresentacionCanonica() {

        String token = generator.generarToken();

        byte[] contenido =
            Base64.getUrlDecoder().decode(token);

        String reconstruido =
            Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(contenido);

        assertEquals(
            token,
            reconstruido
        );
    }

    @Test
    @DisplayName("Dos generaciones consecutivas deben ser diferentes")
    void debeGenerarTokensDiferentes() {

        String primero = generator.generarToken();

        String segundo = generator.generarToken();

        assertNotEquals(
            primero,
            segundo
        );
    }

    @Test
    @DisplayName("No debe producir duplicados en 10000 generaciones")
    void noDebeGenerarDuplicados() {

        int cantidad = 10_000;

        Set<String> tokens =
            new HashSet<>();

        for (int i = 0; i < cantidad; i++) {

            assertTrue(
                tokens.add(
                    generator.generarToken()
                ),
                "Se detecto un token duplicado"
            );
        }

        assertEquals(
            cantidad,
            tokens.size()
        );
    }

    @Test
    @DisplayName("Debe permitir generaciones concurrentes")
    void debePermitirGeneracionConcurrente() {

        int cantidad = 5_000;

        Set<String> tokens =
            IntStream.range(0, cantidad)
                .parallel()
                .mapToObj(
                    indice -> generator.generarToken()
                )
                .collect(Collectors.toSet());

        assertEquals(
            cantidad,
            tokens.size()
        );

        assertTrue(
            tokens.stream()
                .allMatch(
                    token -> token.matches(
                        "[A-Za-z0-9_-]{43}"
                    )
                )
        );
    }

    @Test
    @DisplayName("Debe generar tokens compatibles con RefreshTokenHasher")
    void debeSerCompatibleConHasher() {

        RefreshTokenHasher hasher =
            new RefreshTokenHasher();

        for (int i = 0; i < 100; i++) {

            String token =
                generator.generarToken();

            assertTrue(
                hasher.esFormatoValido(token)
            );

            String hash =
                hasher.calcularHash(token);

            assertNotNull(hash);

            assertTrue(
                hash.matches("[a-f0-9]{64}")
            );
        }
    }

    @Test
    @DisplayName("Instancias diferentes deben generar tokens diferentes")
    void instanciasDiferentesNoDebenRepetirTokens() {

        RefreshTokenGenerator segundoGenerator =
            new RefreshTokenGenerator();

        assertNotEquals(
            generator.generarToken(),
            segundoGenerator.generarToken()
        );
    }
}
