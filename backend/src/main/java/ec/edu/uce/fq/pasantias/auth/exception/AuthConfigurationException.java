
package ec.edu.uce.fq.pasantias.auth.exception;

/**
 * Representa una configuracion de autenticacion
 * inexistente o invalida.
 */
public final class AuthConfigurationException
        extends RuntimeException {

    public AuthConfigurationException(String mensaje) {
        super(mensaje);
    }
}
