
package ec.edu.uce.fq.pasantias.auth.jwt;

import ec.edu.uce.fq.pasantias.auth.exception.JwtConfigurationException;
import ec.edu.uce.fq.pasantias.config.AppProperties;

import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import java.util.Arrays;
import java.util.Base64;

@Component
public class JwtPropertiesValidator {

    public static final int MINIMUM_KEY_BYTES = 32;

    public static final int EXPIRATION_MINUTES = 15;

    private static final String KEY_ALGORITHM =
        "HmacSHA256";

    public SecretKey validarYConstruirClave(
        AppProperties.Jwt properties
    ) {

        if (properties == null) {

            throw new JwtConfigurationException(
                "La configuracion JWT es obligatoria"
            );
        }

        validarExpiracion(properties.expiracionMinutos());

        validarTexto(properties.issuer(), "JWT_ISSUER");

        validarTexto(properties.audience(), "JWT_AUDIENCE");

        byte[] keyBytes = decodificarSecreto(
            properties.secret()
        );

        try {

            validarLongitudClave(keyBytes);

            return new SecretKeySpec(
                keyBytes,
                KEY_ALGORITHM
            );

        } finally {

            Arrays.fill(keyBytes, (byte) 0);
        }
    }

    private void validarExpiracion(
        int expiracionMinutos
    ) {

        if (expiracionMinutos != EXPIRATION_MINUTES) {

            throw new JwtConfigurationException(
                "JWT_EXPIRACION_MINUTOS debe ser igual a 15"
            );
        }
    }

    private void validarTexto(
        String valor,
        String propiedad
    ) {

        if (valor == null || valor.isBlank()) {

            throw new JwtConfigurationException(
                propiedad + " es obligatorio"
            );
        }

        if (!valor.equals(valor.strip())) {

            throw new JwtConfigurationException(
                propiedad + " contiene espacios externos"
            );
        }

        if (valor.codePoints().anyMatch(
            caracter -> Character.isISOControl(caracter)
                || Character.isWhitespace(caracter)
                || Character.isSpaceChar(caracter)
        )) {

            throw new JwtConfigurationException(
                propiedad + " contiene caracteres no permitidos"
            );
        }
    }

    private byte[] decodificarSecreto(
        String secret
    ) {

        if (secret == null || secret.isBlank()) {

            throw new JwtConfigurationException(
                "JWT_SECRET es obligatorio"
            );
        }

        try {

            return Base64.getDecoder().decode(secret);

        } catch (IllegalArgumentException exception) {

            throw new JwtConfigurationException(
                "JWT_SECRET debe estar codificado en Base64 valido"
            );
        }
    }

    private void validarLongitudClave(
        byte[] keyBytes
    ) {

        if (keyBytes.length < MINIMUM_KEY_BYTES) {

            throw new JwtConfigurationException(
                "JWT_SECRET debe contener al menos "
                    + MINIMUM_KEY_BYTES
                    + " bytes despues de decodificar Base64"
            );
        }
    }
}
