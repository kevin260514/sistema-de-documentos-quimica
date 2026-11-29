
package ec.edu.uce.fq.pasantias.auth.model;

import java.util.Locale;

public final class AuthCredentials {

    private static final int LONGITUD_MAXIMA_CORREO = 150;

    private final String correo;
    private final String password;

    public AuthCredentials(String correo, String password) {
        this.correo = normalizarCorreo(correo);
        this.password = validarPassword(password);
    }

    private static String normalizarCorreo(String correo) {

        if (correo == null || correo.isBlank()) {
            throw new IllegalArgumentException(
                "El correo es obligatorio"
            );
        }

        String correoNormalizado = correo.strip()
            .toLowerCase(Locale.ROOT);

        if (correoNormalizado.length() > LONGITUD_MAXIMA_CORREO) {
            throw new IllegalArgumentException(
                "El correo supera la longitud permitida"
            );
        }

        return correoNormalizado;
    }

    private static String validarPassword(String password) {

        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException(
                "La contrasena es obligatoria"
            );
        }

        return password;
    }

    public String getCorreo() {
        return correo;
    }

    public String getPassword() {
        return password;
    }

    @Override
    public String toString() {
        return "AuthCredentials[REDACTED]";
    }
}
