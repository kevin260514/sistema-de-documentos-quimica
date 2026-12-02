
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidCredentialsException;
import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationOutcome;
import ec.edu.uce.fq.pasantias.auth.model.SessionAuthenticationOutcome;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

/**
 * Application authentication entry point.
 *
 * Coordinates credential authentication
 * and initial session issuance.
 */
@Service
public class AuthenticationService {

    private final AuthenticationTransactionService
        transactionService;

    public AuthenticationService(
        AuthenticationTransactionService transactionService
    ) {

        this.transactionService = Objects.requireNonNull(
            transactionService,
            "transactionService"
        );
    }

    // =====================================================
    // CREDENTIAL AUTHENTICATION
    // =====================================================

    @Transactional(
        propagation = Propagation.NEVER
    )
    public AuthResult autenticar(
        AuthCredentials credentials
    ) {

        Objects.requireNonNull(
            credentials,
            "credentials"
        );

        AuthenticationOutcome outcome =
            transactionService.autenticar(
                credentials
            );

        if (!outcome.isSuccess()) {

            throw new InvalidCredentialsException();
        }

        return outcome.getResult()
            .orElseThrow(
                () -> new IllegalStateException(
                    "Resultado de autenticacion inconsistente"
                )
            );
    }

    // =====================================================
    // AUTHENTICATION WITH SESSION ISSUANCE
    // =====================================================

    /**
     * Authenticates the user and creates a new session.
     *
     * Participates in the transaction coordinated by
     * SessionService to ensure atomic refresh and
     * access token issuance.
     *
     * Invalid credential rejections do not trigger
     * rollback, preserving failed login attempts
     * and account lockout information.
     */
    @Transactional(
        propagation = Propagation.REQUIRED,
        noRollbackFor = InvalidCredentialsException.class
    )
    public SessionAuthenticationOutcome autenticarConSesion(
        AuthCredentials credentials,
        String ip
    ) {

        Objects.requireNonNull(
            credentials,
            "credentials"
        );

        SessionAuthenticationOutcome outcome =
            transactionService.autenticarYEmitirSesion(
                credentials,
                ip
            );

        if (!outcome.esExitoso()) {

            throw new InvalidCredentialsException();
        }

        return outcome;
    }
}
