
package ec.edu.uce.fq.pasantias.auth.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record SessionRevocationResult(

    UUID usuarioId,

    UUID familiaId,

    int tokensRevocados,

    Instant fechaRevocacion

) {

    public SessionRevocationResult {

        Objects.requireNonNull(
            usuarioId,
            "usuarioId"
        );

        Objects.requireNonNull(
            fechaRevocacion,
            "fechaRevocacion"
        );

        if (tokensRevocados < 0) {

            throw new IllegalArgumentException(
                "La cantidad de tokens revocados "
                    + "no puede ser negativa"
            );
        }
    }

    public boolean esRevocacionGlobal() {
        return familiaId == null;
    }

    public boolean modificoTokens() {
        return tokensRevocados > 0;
    }

    @Override
    public String toString() {
        return "SessionRevocationResult[REDACTED]";
    }
}
