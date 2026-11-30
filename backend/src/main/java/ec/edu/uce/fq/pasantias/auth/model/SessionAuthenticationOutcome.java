
package ec.edu.uce.fq.pasantias.auth.model;

import java.util.Objects;
import java.util.Optional;

public record SessionAuthenticationOutcome(

    AuthenticationOutcome authenticationOutcome,

    RefreshTokenResult refreshToken

) {

    public SessionAuthenticationOutcome {

        Objects.requireNonNull(
            authenticationOutcome,
            "authenticationOutcome"
        );

        if (authenticationOutcome.isSuccess()) {

            Objects.requireNonNull(
                refreshToken,
                "refreshToken"
            );

            AuthResult authentication =
                authenticationOutcome.getResult()
                    .orElseThrow(
                        () -> new IllegalStateException(
                            "Resultado de autenticacion inconsistente"
                        )
                    );

            if (!authentication.usuarioId().equals(
                    refreshToken.usuarioId()
                )) {

                throw new IllegalArgumentException(
                    "La autenticacion y la sesion "
                        + "deben pertenecer al mismo usuario"
                );
            }

        } else if (refreshToken != null) {

            throw new IllegalArgumentException(
                "Una autenticacion fallida "
                    + "no puede generar una sesion"
            );
        }
    }

    public static SessionAuthenticationOutcome exitoso(
        AuthenticationOutcome authenticationOutcome,
        RefreshTokenResult refreshToken
    ) {

        if (!authenticationOutcome.isSuccess()) {

            throw new IllegalArgumentException(
                "Se requiere una autenticacion exitosa"
            );
        }

        return new SessionAuthenticationOutcome(
            authenticationOutcome,
            refreshToken
        );
    }

    public static SessionAuthenticationOutcome fallido(
        AuthenticationOutcome authenticationOutcome
    ) {

        if (authenticationOutcome.isSuccess()) {

            throw new IllegalArgumentException(
                "Se requiere una autenticacion fallida"
            );
        }

        return new SessionAuthenticationOutcome(
            authenticationOutcome,
            null
        );
    }

    public boolean esExitoso() {
        return authenticationOutcome.isSuccess();
    }

    public Optional<AuthResult> obtenerAutenticacion() {
        return authenticationOutcome.getResult();
    }

    public Optional<RefreshTokenResult> obtenerRefreshToken() {
        return Optional.ofNullable(refreshToken);
    }

    @Override
    public String toString() {
        return "SessionAuthenticationOutcome[REDACTED]";
    }
}
