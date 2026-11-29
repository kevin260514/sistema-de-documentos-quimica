
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidCredentialsException;
import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationOutcome;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

/**
 * Punto de entrada de autenticacion de la aplicacion.
 *
 * Coordina el proceso de autenticacion y comunica
 * su resultado una vez finalizada la transaccion.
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

    /**
     * Autentica al usuario y devuelve su identidad
     * verificada.
     *
     * No admite una transaccion externa activa,
     * evitando conflictos entre transacciones
     * que puedan mantener bloqueos sobre el usuario.
     *
     * Los rechazos se comunican despues de finalizar
     * la transaccion independiente de autenticacion.
     */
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
}
