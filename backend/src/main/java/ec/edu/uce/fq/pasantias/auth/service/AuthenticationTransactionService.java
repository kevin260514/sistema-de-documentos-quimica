
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthParameters;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationOutcome;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationStatus;
import ec.edu.uce.fq.pasantias.auth.model.RefreshTokenResult;
import ec.edu.uce.fq.pasantias.auth.model.SessionAuthenticationOutcome;
import ec.edu.uce.fq.pasantias.auth.provider.AuthProvider;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

@Service
public class AuthenticationTransactionService {

    private final UsuarioRepository usuarioRepository;
    private final AuthProvider authProvider;
    private final AuthParameterService authParameterService;
    private final AuthenticationLockPolicy authenticationLockPolicy;
    private final Clock clock;
    private final RefreshTokenIssuer refreshTokenIssuer;

    public AuthenticationTransactionService(
        UsuarioRepository usuarioRepository,
        AuthProvider authProvider,
        AuthParameterService authParameterService,
        AuthenticationLockPolicy authenticationLockPolicy,
        Clock clock,
        RefreshTokenIssuer refreshTokenIssuer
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

        this.refreshTokenIssuer = Objects.requireNonNull(
            refreshTokenIssuer,
            "refreshTokenIssuer"
        );
    }

    // ========================================================
    // CREDENTIAL AUTHENTICATION
    // ========================================================

    /**
     * Preserves the independent authentication flow
     * introduced in SPEC-004.
     */
    @Transactional(
        propagation = Propagation.REQUIRES_NEW,
        timeout =
            AuthenticationLockPolicy.TRANSACTION_TIMEOUT_SECONDS
    )
    public AuthenticationOutcome autenticar(
        AuthCredentials credentials
    ) {
        return ejecutarAutenticacion(
            credentials
        ).outcome();
    }

    // ========================================================
    // AUTHENTICATION AND SESSION ISSUANCE
    // ========================================================

    /**
     * Authenticates credentials and issues the initial
     * refresh token within the session transaction.
     *
     * The transaction is shared with SessionService
     * to ensure atomic session issuance.
     */
    @Transactional(
        propagation = Propagation.REQUIRED,
        timeout =
            AuthenticationLockPolicy.TRANSACTION_TIMEOUT_SECONDS
    )
    public SessionAuthenticationOutcome autenticarYEmitirSesion(
        AuthCredentials credentials,
        String ip
    ) {

        AuthenticationContext context =
            ejecutarAutenticacion(credentials);

        AuthenticationOutcome outcome =
            context.outcome();

        if (!outcome.isSuccess()) {

            return SessionAuthenticationOutcome.fallido(
                outcome
            );
        }

        Usuario usuario = context.usuario();

        if (usuario == null) {

            throw new IllegalStateException(
                "Contexto de autenticacion inconsistente"
            );
        }

        RefreshTokenResult refreshToken =
            refreshTokenIssuer.emitirTokenInicial(
                usuario,
                ip
            );

        return SessionAuthenticationOutcome.exitoso(
            outcome,
            refreshToken
        );
    }

    // ========================================================
    // SHARED AUTHENTICATION FLOW
    // ========================================================

    private AuthenticationContext ejecutarAutenticacion(
        AuthCredentials credentials
    ) {

        Objects.requireNonNull(
            credentials,
            "credentials"
        );

        if (!authProvider.validarCredenciales(
                credentials
            )) {

            return new AuthenticationContext(
                AuthenticationOutcome.failure(
                    AuthenticationStatus.INVALID_PASSWORD_FORMAT
                ),
                null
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

            return new AuthenticationContext(
                outcome,
                null
            );
        }

        AuthenticationOutcome resultado =
            procesarResultado(
                usuario,
                outcome,
                parametros,
                ahora
            );

        return new AuthenticationContext(
            resultado,
            usuario
        );
    }

    // ========================================================
    // AUTHENTICATION OUTCOME PROCESSING
    // ========================================================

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

        usuario.registrarAccesoExitoso(
            ahora
        );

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

    // ========================================================
    // INTERNAL AUTHENTICATION CONTEXT
    // ========================================================

    private record AuthenticationContext(
        AuthenticationOutcome outcome,
        Usuario usuario
    ) {

        private AuthenticationContext {

            Objects.requireNonNull(
                outcome,
                "outcome"
            );
        }

        @Override
        public String toString() {
            return "AuthenticationContext[REDACTED]";
        }
    }
}
