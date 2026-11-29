
package ec.edu.uce.fq.pasantias.auth.policy;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidPasswordException;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Centraliza las reglas de validacion de contrasenas.
 */
@Component
public class PasswordPolicy {

    private static final int LONGITUD_MINIMA = 15;

    private static final int MAXIMO_BYTES_BCRYPT = 72;

    /**
     * Valida una contrasena nueva.
     */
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
    }

    /**
     * Valida los limites tecnicos de BCrypt sin
     * aplicar la politica de contrasenas nuevas.
     */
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
}
