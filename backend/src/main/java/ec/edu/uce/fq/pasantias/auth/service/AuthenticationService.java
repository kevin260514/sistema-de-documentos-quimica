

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
 * Punto de entrada de autenticacion de la aplicacion.
 *
 * Coordina la autenticacion de credenciales y la
 * emision inicial de sesiones.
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
     * Autentica al usuario y establece una nueva sesion.
     *
     * La verificacion de credenciales y la persistencia
     * del refresh token se ejecutan atomicamente dentro
     * del servicio transaccional.
     *
     * Los rechazos se comunican despues de finalizar
     * la transaccion, preservando los intentos fallidos.
     */
    @Transactional(
        propagation = Propagation.NEVER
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
