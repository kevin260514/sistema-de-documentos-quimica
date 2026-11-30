
package ec.edu.uce.fq.pasantias.auth.model;

import java.time.Instant;
import java.util.Objects;

public record AccessToken(
    String tokenValue,
    Instant issuedAt,
    Instant expiresAt,
    String tokenType
) {

    public static final String TOKEN_TYPE = "Bearer";

    public AccessToken {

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

        Objects.requireNonNull(
            tokenType,
            "tokenType"
        );

        if (tokenValue.isBlank()) {

            throw new IllegalArgumentException(
                "El access token no puede estar vacio"
            );
        }

        if (!expiresAt.isAfter(issuedAt)) {

            throw new IllegalArgumentException(
                "La expiracion debe ser posterior a la emision"
            );
        }

        if (!TOKEN_TYPE.equals(tokenType)) {

            throw new IllegalArgumentException(
                "Tipo de token no permitido"
            );
        }
    }

    public AccessToken(
        String tokenValue,
        Instant issuedAt,
        Instant expiresAt
    ) {

        this(
            tokenValue,
            issuedAt,
            expiresAt,
            TOKEN_TYPE
        );
    }

    @Override
    public String toString() {

        return "AccessToken[REDACTED]";
    }
}
