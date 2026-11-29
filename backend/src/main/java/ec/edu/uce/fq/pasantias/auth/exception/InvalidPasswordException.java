
package ec.edu.uce.fq.pasantias.auth.exception;

/**
 * Representa el incumplimiento de la politica
 * de seguridad de contrasenas.
 */
public final class InvalidPasswordException
        extends RuntimeException {

    public InvalidPasswordException(String mensaje) {
        super(mensaje);
    }
}
