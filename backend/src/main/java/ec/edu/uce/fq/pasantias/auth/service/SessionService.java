
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidCredentialsException;
import ec.edu.uce.fq.pasantias.auth.exception.InvalidRefreshTokenException;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtService;
import ec.edu.uce.fq.pasantias.auth.model.AccessToken;
import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.auth.model.RefreshTokenResult;
import ec.edu.uce.fq.pasantias.auth.model.RefreshTokenRotationResult;
import ec.edu.uce.fq.pasantias.auth.model.SessionAuthenticationOutcome;
import ec.edu.uce.fq.pasantias.auth.model.SessionResult;
import ec.edu.uce.fq.pasantias.auth.model.SessionRevocationResult;
import ec.edu.uce.fq.pasantias.auth.refresh.RefreshTokenOperations;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

/**
 * Coordinates authentication and session management.
 *
 * Ensures atomic access and refresh token issuance,
 * while preserving expected security-related rejections.
 */
@Service
@Transactional(propagation = Propagation.NEVER)
public class SessionService {

    private final AuthenticationService authenticationService;
    private final JwtService jwtService;
    private final RefreshTokenOperations refreshTokenOperations;

    public SessionService(
        AuthenticationService authenticationService,
        JwtService jwtService,
        RefreshTokenOperations refreshTokenOperations
    ) {

        this.authenticationService = Objects.requireNonNull(
            authenticationService,
            "authenticationService"
        );

        this.jwtService = Objects.requireNonNull(
            jwtService,
            "jwtService"
        );

        this.refreshTokenOperations = Objects.requireNonNull(
            refreshTokenOperations,
            "refreshTokenOperations"
        );
    }

    // =====================================================
    // SESSION LOGIN
    // =====================================================

    /**
     * Authenticates credentials and issues both tokens
     * within a single transaction.
     *
     * Expected credential rejections preserve failed
     * authentication attempts and account lockouts.
     */
    @Transactional(
        propagation = Propagation.REQUIRES_NEW,
        timeout =
            AuthenticationLockPolicy.TRANSACTION_TIMEOUT_SECONDS,
        noRollbackFor = InvalidCredentialsException.class
    )
    public SessionResult iniciarSesion(
        AuthCredentials credentials,
        String ip
    ) {

        Objects.requireNonNull(
            credentials,
            "credentials"
        );

        SessionAuthenticationOutcome outcome =
            authenticationService.autenticarConSesion(
                credentials,
                ip
            );

        AuthResult authentication =
            outcome.obtenerAutenticacion()
                .orElseThrow(
                    () -> new IllegalStateException(
                        "Autenticacion inconsistente"
                    )
                );

        RefreshTokenResult refreshToken =
            outcome.obtenerRefreshToken()
                .orElseThrow(
                    () -> new IllegalStateException(
                        "Sesion inconsistente"
                    )
                );

        return construirSesion(
            authentication,
            refreshToken
        );
    }

    // =====================================================
    // SESSION REFRESH
    // =====================================================

    /**
     * Rotates the refresh token and issues a new access
     * token within the same transaction.
     *
     * Expected refresh token rejections preserve
     * security-related session revocations.
     */
    @Transactional(
        propagation = Propagation.REQUIRES_NEW,
        timeout =
            AuthenticationLockPolicy.TRANSACTION_TIMEOUT_SECONDS,
        noRollbackFor = InvalidRefreshTokenException.class
    )
    public SessionResult renovarSesion(
        String tokenValue,
        String ip
    ) {

        RefreshTokenRotationResult outcome =
            refreshTokenOperations.rotarToken(
                tokenValue,
                ip
            );

        if (!outcome.esExitoso()) {

            throw new InvalidRefreshTokenException();
        }

        return construirSesion(
            outcome.authentication(),
            outcome.refreshToken()
        );
    }

    // =====================================================
    // SINGLE SESSION LOGOUT
    // =====================================================

    public SessionRevocationResult cerrarSesion(
        UUID usuarioId,
        UUID familiaId
    ) {

        Objects.requireNonNull(
            usuarioId,
            "usuarioId"
        );

        Objects.requireNonNull(
            familiaId,
            "familiaId"
        );

        return refreshTokenOperations.revocarSesion(
            usuarioId,
            familiaId
        );
    }

    // =====================================================
    // GLOBAL SESSION LOGOUT
    // =====================================================

    public SessionRevocationResult cerrarTodasLasSesiones(
        UUID usuarioId
    ) {

        Objects.requireNonNull(
            usuarioId,
            "usuarioId"
        );

        return refreshTokenOperations
            .revocarTodasLasSesiones(usuarioId);
    }

    // =====================================================
    // ATOMIC SESSION CONSTRUCTION
    // =====================================================

    private SessionResult construirSesion(
        AuthResult authentication,
        RefreshTokenResult refreshToken
    ) {

        Objects.requireNonNull(
            authentication,
            "authentication"
        );

        Objects.requireNonNull(
            refreshToken,
            "refreshToken"
        );

        AccessToken accessToken =
            jwtService.generarAccessToken(
                authentication,
                refreshToken
            );

        return new SessionResult(
            authentication,
            accessToken,
            refreshToken
        );
    }
}
