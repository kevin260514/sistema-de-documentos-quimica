
package ec.edu.uce.fq.pasantias.auth.exception;

public final class RefreshTokenConfigurationException
        extends RuntimeException {

    public RefreshTokenConfigurationException(
        String mensaje
    ) {
        super(mensaje);
    }
}
