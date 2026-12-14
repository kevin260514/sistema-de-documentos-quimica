
package ec.edu.uce.fq.pasantias.auth.policy;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidPasswordException;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

/**
 * Centralizes password validation rules.
 *
 * Separates technical BCrypt restrictions from
 * the security policy for new passwords.
 */
@Component
public class PasswordPolicy {

    private static final int LONGITUD_MINIMA = 15;

    private static final int MAXIMO_BYTES_BCRYPT = 72;

    private static final Set<String> COMMON_PASSWORDS = Set.of(
        "password12345678",
        "123456789012345",
        "1234567890123456",
        "qwertyuiopasdfgh",
        "administrator123",
        "contrasena123456"
    );

    // =====================================================
    // NEW PASSWORD POLICY
    // =====================================================

    public void validarNuevaPassword(String password) {

        validarLimitesTecnicos(password);

        int longitud = password.codePointCount(
            0,
            password.length()
        );

        if (longitud < LONGITUD_MINIMA) {

            throw new InvalidPasswordException(
                "La contrasena debe contener al menos "
                    + LONGITUD_MINIMA
                    + " caracteres"
            );
        }

        if (COMMON_PASSWORDS.contains(
                password.toLowerCase(Locale.ROOT)
            )) {

            throw new InvalidPasswordException(
                "La contrasena no cumple la politica de seguridad"
            );
        }
    }

    // =====================================================
    // BCRYPT TECHNICAL RESTRICTIONS
    // =====================================================

    public void validarLimitesTecnicos(String password) {

        if (password == null || password.isEmpty()) {

            throw new InvalidPasswordException(
                "La contrasena es obligatoria"
            );
        }

        if (!StandardCharsets.UTF_8
                .newEncoder()
                .canEncode(password)) {

            throw new InvalidPasswordException(
                "La contrasena contiene caracteres invalidos"
            );
        }

        int longitudBytes = password
            .getBytes(StandardCharsets.UTF_8)
            .length;

        if (longitudBytes > MAXIMO_BYTES_BCRYPT) {

            throw new InvalidPasswordException(
                "La contrasena supera el limite de "
                    + MAXIMO_BYTES_BCRYPT
                    + " bytes UTF-8"
            );
        }
    }

    // =====================================================
    // NON-THROWING TECHNICAL VALIDATION
    // =====================================================

    public boolean cumpleLimitesTecnicos(String password) {

        try {

            validarLimitesTecnicos(password);

            return true;

        } catch (InvalidPasswordException exception) {

            return false;
        }
    }
}
