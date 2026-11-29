
package ec.edu.uce.fq.pasantias.auth.exception;

/**
 * Representa el rechazo de una solicitud
 * de autenticacion.
 */
public final class InvalidCredentialsException
        extends RuntimeException {

    private static final String MENSAJE =
        "Credenciales invalidas";

    public InvalidCredentialsException() {
        super(MENSAJE);
    }
}
