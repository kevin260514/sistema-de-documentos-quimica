
package ec.edu.uce.fq.pasantias.auth.model;

import java.util.Objects;
import java.util.Optional;

/**
 * Representa el resultado interno de una
 * operacion transaccional de autenticacion.
 *
 * Permite confirmar los cambios persistentes
 * antes de comunicar un rechazo.
 */
public final class AuthenticationOutcome {

    private final AuthenticationStatus status;

    private final AuthResult result;

    private AuthenticationOutcome(
        AuthenticationStatus status,
        AuthResult result
    ) {

        this.status = Objects.requireNonNull(
            status,
            "status"
        );

        if (status == AuthenticationStatus.SUCCESS
                && result == null) {

            throw new IllegalArgumentException(
                "Un resultado exitoso requiere AuthResult"
            );
        }

        if (status != AuthenticationStatus.SUCCESS
                && result != null) {

            throw new IllegalArgumentException(
                "Un resultado fallido no puede contener AuthResult"
            );
        }

        this.result = result;
    }

    public static AuthenticationOutcome success(
        AuthResult result
    ) {

        return new AuthenticationOutcome(
            AuthenticationStatus.SUCCESS,
            Objects.requireNonNull(
                result,
                "result"
            )
        );
    }

    public static AuthenticationOutcome failure(
        AuthenticationStatus status
    ) {

        Objects.requireNonNull(
            status,
            "status"
        );

        if (status == AuthenticationStatus.SUCCESS) {

            throw new IllegalArgumentException(
                "SUCCESS no representa un rechazo"
            );
        }

        return new AuthenticationOutcome(
            status,
            null
        );
    }

    public boolean isSuccess() {

        return status == AuthenticationStatus.SUCCESS;
    }

    public AuthenticationStatus getStatus() {

        return status;
    }

    public Optional<AuthResult> getResult() {

        return Optional.ofNullable(result);
    }

    @Override
    public String toString() {

        return "AuthenticationOutcome[REDACTED]";
    }
}
