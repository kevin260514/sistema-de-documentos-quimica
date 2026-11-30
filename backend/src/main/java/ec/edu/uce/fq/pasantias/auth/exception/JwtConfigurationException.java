
package ec.edu.uce.fq.pasantias.auth.exception;

/**
 * Representa errores en la configuracion
 * de seguridad JWT.
 */
public final class JwtConfigurationException
        extends RuntimeException {

    public JwtConfigurationException(
        String mensaje
    ) {

        super(mensaje);
    }
}
