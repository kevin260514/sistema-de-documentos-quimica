
package ec.edu.uce.fq.pasantias.auth.exception;

public final class SessionIssuanceException
        extends RuntimeException {

    public SessionIssuanceException() {
        super("No fue posible establecer la sesion");
    }
}
