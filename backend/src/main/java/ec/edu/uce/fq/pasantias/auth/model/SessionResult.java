
package ec.edu.uce.fq.pasantias.auth.model;

import java.util.Objects;
import java.util.UUID;

public record SessionResult(

    AuthResult authentication,

    AccessToken accessToken,

    RefreshTokenResult refreshToken

) {

    public SessionResult {

        Objects.requireNonNull(
            authentication,
            "authentication"
        );

        Objects.requireNonNull(
            accessToken,
            "accessToken"
        );

        Objects.requireNonNull(
            refreshToken,
            "refreshToken"
        );

        if (!authentication.usuarioId().equals(
                refreshToken.usuarioId()
            )) {

            throw new IllegalArgumentException(
                "Los componentes de la sesion "
                    + "deben pertenecer al mismo usuario"
            );
        }
    }

    public UUID usuarioId() {
        return authentication.usuarioId();
    }

    public UUID familiaId() {
        return refreshToken.familiaId();
    }

    public boolean debeCambiarPassword() {
        return authentication.debeCambiarPassword();
    }

    @Override
    public String toString() {
        return "SessionResult[REDACTED]";
    }
}
