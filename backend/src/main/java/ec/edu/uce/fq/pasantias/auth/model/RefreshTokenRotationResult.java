
package ec.edu.uce.fq.pasantias.auth.model;

import java.util.Objects;

public record RefreshTokenRotationResult(

    RefreshTokenRotationStatus status,

    AuthResult authentication,

    RefreshTokenResult refreshToken

) {

    public RefreshTokenRotationResult {

        Objects.requireNonNull(
            status,
            "status"
        );

        if (status == RefreshTokenRotationStatus.EXITOSO) {

            Objects.requireNonNull(
                authentication,
                "authentication"
            );

            Objects.requireNonNull(
                refreshToken,
                "refreshToken"
            );

            if (!authentication.usuarioId().equals(
                    refreshToken.usuarioId()
                )) {

                throw new IllegalArgumentException(
                    "Los resultados deben pertenecer "
                        + "al mismo usuario"
                );
            }

        } else {

            if (authentication != null
                    || refreshToken != null) {

                throw new IllegalArgumentException(
                    "Un resultado fallido no puede "
                        + "contener credenciales"
                );
            }
        }
    }

    public static RefreshTokenRotationResult exitoso(
        AuthResult authentication,
        RefreshTokenResult refreshToken
    ) {
        return new RefreshTokenRotationResult(
            RefreshTokenRotationStatus.EXITOSO,
            authentication,
            refreshToken
        );
    }

    public static RefreshTokenRotationResult fallido(
        RefreshTokenRotationStatus status
    ) {
        Objects.requireNonNull(
            status,
            "status"
        );

        if (status == RefreshTokenRotationStatus.EXITOSO) {

            throw new IllegalArgumentException(
                "El estado exitoso no representa un fallo"
            );
        }

        return new RefreshTokenRotationResult(
            status,
            null,
            null
        );
    }

    public boolean esExitoso() {
        return status
            == RefreshTokenRotationStatus.EXITOSO;
    }

    public boolean detectoReutilizacion() {
        return status
            == RefreshTokenRotationStatus.TOKEN_REUTILIZADO;
    }

    @Override
    public String toString() {
        return "RefreshTokenRotationResult[REDACTED]";
    }
}
