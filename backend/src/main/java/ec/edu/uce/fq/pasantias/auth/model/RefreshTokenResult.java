
package ec.edu.uce.fq.pasantias.auth.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record RefreshTokenResult(

    UUID usuarioId,

    UUID familiaId,

    String tokenValue,

    Instant issuedAt,

    Instant expiresAt

) {

    private static final Duration MAXIMUM_DURATION =
        Duration.ofHours(8);

    public RefreshTokenResult {

        Objects.requireNonNull(
            usuarioId,
            "usuarioId"
        );

        Objects.requireNonNull(
            familiaId,
            "familiaId"
        );

        Objects.requireNonNull(
            tokenValue,
            "tokenValue"
        );

        Objects.requireNonNull(
            issuedAt,
            "issuedAt"
        );

        Objects.requireNonNull(
            expiresAt,
            "expiresAt"
        );

        if (tokenValue.isBlank()) {

            throw new IllegalArgumentException(
                "El refresh token es obligatorio"
            );
        }

        if (!expiresAt.isAfter(issuedAt)) {

            throw new IllegalArgumentException(
                "La expiracion debe ser posterior a la emision"
            );
        }

        Duration duration = Duration.between(
            issuedAt,
            expiresAt
        );

        if (duration.compareTo(MAXIMUM_DURATION) > 0) {

            throw new IllegalArgumentException(
                "La vigencia del refresh token "
                    + "no puede superar ocho horas"
            );
        }
    }

    public boolean estaExpirado(
        Instant instanteActual
    ) {
        Objects.requireNonNull(
            instanteActual,
            "instanteActual"
        );

        return !expiresAt.isAfter(instanteActual);
    }

    public Duration obtenerDuracionRestante(
        Instant instanteActual
    ) {
        Objects.requireNonNull(
            instanteActual,
            "instanteActual"
        );

        if (estaExpirado(instanteActual)) {
            return Duration.ZERO;
        }

        if (instanteActual.isBefore(issuedAt)) {

            throw new IllegalArgumentException(
                "El instante no puede preceder a la emision"
            );
        }

        return Duration.between(
            instanteActual,
            expiresAt
        );
    }

    @Override
    public String toString() {
        return "RefreshTokenResult[REDACTED]";
    }
}
