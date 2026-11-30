
package ec.edu.uce.fq.pasantias.auth.refresh;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

@Component
public final class RefreshTokenGenerator {

    private static final int TOKEN_BYTES = 32;

    private static final Base64.Encoder TOKEN_ENCODER =
        Base64.getUrlEncoder().withoutPadding();

    private final SecureRandom secureRandom;

    public RefreshTokenGenerator() {
        this.secureRandom = new SecureRandom();
    }

    /**
     * Genera un refresh token opaco de 256 bits
     * mediante un generador criptograficamente seguro.
     *
     * El resultado contiene 43 caracteres Base64 URL-safe
     * sin padding.
     *
     * El token generado no debe almacenarse directamente
     * en la base de datos ni registrarse en logs.
     */
    public String generarToken() {

        byte[] tokenBytes = new byte[TOKEN_BYTES];

        try {

            secureRandom.nextBytes(tokenBytes);

            return TOKEN_ENCODER.encodeToString(
                tokenBytes
            );

        } finally {

            Arrays.fill(tokenBytes, (byte) 0);
        }
    }
}
