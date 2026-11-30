package ec.edu.uce.fq.pasantias.auth.exception;

public final class InvalidRefreshTokenException
        extends RuntimeException {

    public InvalidRefreshTokenException() {
        super("Refresh token invalido");
    }
}
