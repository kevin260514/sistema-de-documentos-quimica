
package ec.edu.uce.fq.pasantias.auth.refresh;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.regex.Pattern;

@Component
public final class RefreshTokenHasher {

    private static final String HASH_ALGORITHM = "SHA-256";

    private static final int TOKEN_BYTES = 32;

    private static final int TOKEN_LENGTH = 43;

    private static final Pattern TOKEN_PATTERN =
        Pattern.compile("^[A-Za-z0-9_-]{43}$");

    private static final Base64.Decoder TOKEN_DECODER =
        Base64.getUrlDecoder();

    private static final Base64.Encoder TOKEN_ENCODER =
        Base64.getUrlEncoder().withoutPadding();

    private static final HexFormat HEX_FORMAT =
        HexFormat.of();

    /**
     * Verifica que el token tenga un formato
     * Base64 URL-safe canonico de 256 bits.
     */
    public boolean esFormatoValido(String token) {

        if (token == null
                || token.length() != TOKEN_LENGTH
                || !TOKEN_PATTERN.matcher(token).matches()) {

            return false;
        }

        byte[] decodedBytes = null;

        try {

            decodedBytes = TOKEN_DECODER.decode(token);

            if (decodedBytes.length != TOKEN_BYTES) {
                return false;
            }

            return TOKEN_ENCODER
                .encodeToString(decodedBytes)
                .equals(token);

        } catch (IllegalArgumentException exception) {

            return false;

        } finally {

            if (decodedBytes != null) {

                Arrays.fill(
                    decodedBytes,
                    (byte) 0
                );
            }
        }
    }

    /**
     * Calcula el hash SHA-256 del token canonico.
     *
     * Devuelve una representacion hexadecimal
     * de 64 caracteres en minusculas.
     */
    public String calcularHash(String token) {

        if (!esFormatoValido(token)) {

            throw new IllegalArgumentException(
                "Refresh token invalido"
            );
        }

        byte[] tokenBytes =
            token.getBytes(StandardCharsets.US_ASCII);

        byte[] hashBytes = null;

        try {

            MessageDigest digest =
                MessageDigest.getInstance(
                    HASH_ALGORITHM
                );

            hashBytes = digest.digest(tokenBytes);

            return HEX_FORMAT.formatHex(hashBytes);

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                "Algoritmo de hash no disponible",
                exception
            );

        } finally {

            Arrays.fill(tokenBytes, (byte) 0);

            if (hashBytes != null) {

                Arrays.fill(hashBytes, (byte) 0);
            }
        }
    }
}
