
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthParameters;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationOutcome;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationStatus;
import ec.edu.uce.fq.pasantias.auth.provider.AuthProvider;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

/**
 * Gestiona las operaciones transaccionales
 * asociadas a la autenticacion.
 *
 * Aplica limites operativos de espera para
 * evitar bloqueos prolongados en PostgreSQL.
 */
@Service
public class AuthenticationTransactionService {

    private final UsuarioRepository usuarioRepository;

    private final AuthProvider authProvider;

    private final AuthParameterService authParameterService;

    private final AuthenticationLockPolicy authenticationLockPolicy;

    private final Clock clock;

    public AuthenticationTransactionService(
        UsuarioRepository usuarioRepository,
        AuthProvider authProvider,
        AuthParameterService authParameterService,
        AuthenticationLockPolicy authenticationLockPolicy,
        Clock clock
    ) {

        this.usuarioRepository = Objects.requireNonNull(
            usuarioRepository,
            "usuarioRepository"
        );

        this.authProvider = Objects.requireNonNull(
            authProvider,
            "authProvider"
        );

        this.authParameterService = Objects.requireNonNull(
            authParameterService,
            "authParameterService"
        );

        this.authenticationLockPolicy = Objects.requireNonNull(
            authenticationLockPolicy,
            "authenticationLockPolicy"
        );

        this.clock = Objects.requireNonNull(
            clock,
            "clock"
        );
    }

    /**
     * Ejecuta una autenticacion dentro de una
     * transaccion independiente.
     *
     * Los rechazos esperados se devuelven como
     * resultados internos, evitando un rollback
     * involuntario de los intentos fallidos.
     *
     * Los errores de infraestructura se propagan
     * y provocan el rollback de la transaccion.
     */
    @Transactional(
        propagation = Propagation.REQUIRES_NEW,
        timeout = AuthenticationLockPolicy.TRANSACTION_TIMEOUT_SECONDS
    )
    public AuthenticationOutcome autenticar(
        AuthCredentials credentials
    ) {

        Objects.requireNonNull(
            credentials,
            "credentials"
        );

        if (!authProvider
                .validarCredenciales(credentials)) {

            return AuthenticationOutcome.failure(
                AuthenticationStatus.INVALID_PASSWORD_FORMAT
            );
        }

        authenticationLockPolicy.aplicar();

        AuthParameters parametros =
            authParameterService.obtenerParametros();

        Usuario usuario = usuarioRepository
            .findByCorreoForUpdate(
                credentials.getCorreo()
            )
            .orElse(null);

        Instant ahora = clock.instant();

        AuthenticationOutcome outcome =
            authProvider.evaluarCredenciales(
                credentials,
                usuario,
                ahora
            );

        if (usuario == null) {

            return outcome;
        }

        return procesarResultado(
            usuario,
            outcome,
            parametros,
            ahora
        );
    }

    private AuthenticationOutcome procesarResultado(
        Usuario usuario,
        AuthenticationOutcome outcome,
        AuthParameters parametros,
        Instant ahora
    ) {

        return switch (outcome.getStatus()) {

            case SUCCESS ->
                registrarAccesoExitoso(
                    usuario,
                    outcome,
                    ahora
                );

            case INVALID_CREDENTIALS ->
                registrarIntentoFallido(
                    usuario,
                    parametros,
                    ahora
                );

            default -> outcome;
        };
    }

    private AuthenticationOutcome registrarAccesoExitoso(
        Usuario usuario,
        AuthenticationOutcome outcome,
        Instant ahora
    ) {

        usuario.registrarAccesoExitoso(ahora);

        return outcome;
    }

    private AuthenticationOutcome registrarIntentoFallido(
        Usuario usuario,
        AuthParameters parametros,
        Instant ahora
    ) {

        restablecerBloqueoExpirado(
            usuario,
            ahora
        );

        usuario.registrarIntentoFallido();

        if (usuario.getIntentosFallidos()
                >= parametros.intentosBloqueo()) {

            Instant bloqueadoHasta =
                ahora.plus(
                    parametros.duracionBloqueo()
                );

            usuario.bloquearHasta(
                bloqueadoHasta
            );

            return AuthenticationOutcome.failure(
                AuthenticationStatus.ACCOUNT_NEWLY_LOCKED
            );
        }

        return AuthenticationOutcome.failure(
            AuthenticationStatus.INVALID_CREDENTIALS
        );
    }

    private void restablecerBloqueoExpirado(
        Usuario usuario,
        Instant ahora
    ) {

        if (usuario.getBloqueadoHasta() != null
                && !usuario.estaBloqueado(ahora)) {

            usuario.desbloquear();
        }
    }
}
